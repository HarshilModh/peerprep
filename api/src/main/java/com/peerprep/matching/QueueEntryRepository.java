package com.peerprep.matching;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QueueEntryRepository extends JpaRepository<QueueEntry, UUID> {

  Optional<QueueEntry> findByUserIdAndStatus(UUID userId, QueueStatus status);

  Optional<QueueEntry> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

  Optional<QueueEntry> findByUserIdAndMatchedSessionId(UUID userId, UUID matchedSessionId);

  List<QueueEntry> findByStatusAndCreatedAtBefore(QueueStatus status, Instant cutoff);

  /**
   * Invariant 6: conditional transition — 0 rows updated means there was no WAITING entry (already
   * matched/cancelled in a race), which is a normal outcome, not an error.
   */
  @Modifying(clearAutomatically = true)
  @Query(
      """
      update QueueEntry e
         set e.status = :to
       where e.userId = :userId
         and e.status = :from
      """)
  int transitionForUser(
      @Param("userId") UUID userId, @Param("from") QueueStatus from, @Param("to") QueueStatus to);

  /** Maintenance sweep: WAITING -> EXPIRED, losing to a concurrent match is a normal 0. */
  @Modifying(clearAutomatically = true)
  @Query(
      """
      update QueueEntry e
         set e.status = com.peerprep.matching.QueueStatus.EXPIRED
       where e.id = :entryId
         and e.status = com.peerprep.matching.QueueStatus.WAITING
      """)
  int expireIfWaiting(@Param("entryId") UUID entryId);

  /**
   * Invariant 6 requeue as a single race-free statement. ON CONFLICT against the partial unique
   * index (one WAITING row per user): if the user re-joined on their own meanwhile — even in a
   * transaction that hasn't committed yet — this is a silent 0 instead of a unique violation, which
   * in Postgres would abort the caller's entire transaction.
   */
  @Modifying
  @Query(
      value =
          """
          insert into queue_entries
              (id, user_id, topic, difficulty, language, status, joined_at, created_at)
          values
              (:id, :userId, :topic, :difficulty, :language, 'WAITING', :joinedAt, :createdAt)
          on conflict (user_id) where status = 'WAITING' do nothing
          """,
      nativeQuery = true)
  int insertWaitingIfAbsent(
      @Param("id") UUID id,
      @Param("userId") UUID userId,
      @Param("topic") String topic,
      @Param("difficulty") String difficulty,
      @Param("language") String language,
      @Param("joinedAt") Instant joinedAt,
      @Param("createdAt") Instant createdAt);

  /**
   * Relaxation sweep input: entries old enough to have widened their search, in topics where a
   * partner is even possible (2+ waiting). Oldest first, so the longest-waiting get first pick.
   */
  @Query(
      """
      select e.id from QueueEntry e
       where e.status = com.peerprep.matching.QueueStatus.WAITING
         and e.joinedAt <= :cutoff
         and e.topic in (
             select w.topic from QueueEntry w
              where w.status = com.peerprep.matching.QueueStatus.WAITING
              group by w.topic
             having count(w) >= 2)
       order by e.joinedAt
      """)
  List<UUID> findRelaxedWaitingIdsInBusyTopics(@Param("cutoff") Instant cutoff);

  // ======================== QUEUE STATS (dashboard, read-only) =============================

  interface TopicCount {
    String getTopic();

    long getWaiting();
  }

  interface TopicWait {
    String getTopic();

    Double getAvgSeconds();
  }

  @Query(
      value =
          """
          select topic as topic, count(*) as waiting
            from queue_entries
           where status = 'WAITING'
           group by topic
          """,
      nativeQuery = true)
  List<TopicCount> countWaitingByTopic();

  /**
   * Average time from joining to being matched, per topic, for matches made since {@code since}.
   */
  @Query(
      value =
          """
          select q.topic as topic,
                 avg(extract(epoch from (s.created_at - q.joined_at))) as avgSeconds
            from queue_entries q
            join sessions s on s.id = q.matched_session_id
           where q.status = 'MATCHED'
             and s.created_at >= :since
           group by q.topic
          """,
      nativeQuery = true)
  List<TopicWait> averageWaitByTopicSince(@Param("since") Instant since);

  // ======================== PAIRING ENGINE CORE (invariant 1) ==============================

  /**
   * Serializes match attempts per TOPIC across all API instances. An advisory xact lock is released
   * automatically at commit/rollback. JPQL has no advisory locks, hence native.
   *
   * <p>Per topic (not per exact bucket) because compatibility now crosses difficulty and language
   * within a topic: two joins that could pair with each other must never scan concurrently, or each
   * would miss the other's uncommitted row and both would wait forever.
   */
  @Query(value = "select pg_advisory_xact_lock(:key)", nativeQuery = true)
  Object advisoryXactLock(@Param("key") long key);

  /**
   * Maintenance sweep: re-lock an already-committed WAITING entry before retrying its match. SKIP
   * LOCKED: if a cancel or another matcher holds it right now, that transaction decides its fate.
   */
  @Query(
      value =
          """
          select * from queue_entries
           where id = :entryId
             and status = 'WAITING'
           for update skip locked
          """,
      nativeQuery = true)
  Optional<QueueEntry> lockIfWaiting(@Param("entryId") UUID entryId);

  /**
   * Best compatible WAITING candidate, locked. Compatible = same topic, not ourselves, not
   * excluded, difficulty distance within the larger search reach of the two entries, and same
   * language unless the topic is language-agnostic or either side has reached BROAD. Best =
   * smallest difficulty distance, then same language, then longest waiting (FIFO).
   *
   * <p>Reach per candidate is derived from its joined_at against cutoffs computed from the injected
   * Clock (never SQL now()) so tests control time. The difficulty array must list Difficulty enum
   * constants in ascending order. SKIP LOCKED: a row locked by another transaction is being decided
   * right now — skip it instead of blocking (or deadlocking). {@code excluded} accumulates
   * ineligible candidates (own entry, 24h-rematch partners) so re-querying doesn't return the same
   * locked row forever. JPQL has no FOR UPDATE SKIP LOCKED, hence native.
   */
  @Query(
      value =
          """
          select c.*
            from queue_entries c
           cross join lateral (
                 select abs(array_position(array['EASY', 'MEDIUM', 'HARD'], c.difficulty)
                          - array_position(array['EASY', 'MEDIUM', 'HARD'],
                                           cast(:difficulty as text))) as distance,
                        case when c.joined_at <= :broadCutoff then 2
                             when c.joined_at <= :adjacentCutoff then 1
                             else 0
                        end as reach
                 ) m
           where c.status = 'WAITING'
             and c.topic = :topic
             and c.user_id <> :userId
             and c.id not in (:excluded)
             and m.distance <= greatest(:ownReach, m.reach)
             and (:languageAgnostic
                  or c.language = :language
                  or greatest(:ownReach, m.reach) >= 2)
           order by m.distance, (c.language <> :language), c.joined_at
           limit 1
             for update of c skip locked
          """,
      nativeQuery = true)
  Optional<QueueEntry> lockBestCompatible(
      @Param("topic") String topic,
      @Param("difficulty") String difficulty,
      @Param("language") String language,
      @Param("languageAgnostic") boolean languageAgnostic,
      @Param("userId") UUID userId,
      @Param("ownReach") int ownReach,
      @Param("adjacentCutoff") Instant adjacentCutoff,
      @Param("broadCutoff") Instant broadCutoff,
      @Param("excluded") Collection<UUID> excluded);

  /**
   * The exactly-once gate: 0 rows updated means the entry left WAITING in a race we lost — a normal
   * outcome (invariant 1), never an error.
   */
  @Modifying(clearAutomatically = true)
  @Query(
      """
      update QueueEntry e
         set e.status = com.peerprep.matching.QueueStatus.MATCHED,
             e.matchedSessionId = :sessionId
       where e.id = :entryId
         and e.status = com.peerprep.matching.QueueStatus.WAITING
      """)
  int markMatchedIfWaiting(@Param("entryId") UUID entryId, @Param("sessionId") UUID sessionId);
}
