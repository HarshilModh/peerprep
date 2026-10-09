package com.peerprep.matching;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.common.exception.AlreadyInQueueException;
import com.peerprep.common.exception.AlreadyInSessionException;
import com.peerprep.common.exception.IncompleteQueueCriteriaException;
import com.peerprep.common.exception.ResourceNotFoundException;
import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.matching.dto.QueueEntryDto;
import com.peerprep.matching.dto.QueueStatsDto;
import com.peerprep.realtime.MatchFoundEvent;
import com.peerprep.realtime.PresenceService;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import com.peerprep.user.UserPreferences;
import com.peerprep.user.UserPreferencesRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MatchingService {

  private static final Duration REMATCH_WINDOW = Duration.ofHours(24);
  private static final Duration WAIT_STATS_WINDOW = Duration.ofHours(24);
  private static final int MAX_CANDIDATES_PER_JOIN = 25;

  private final QueueEntryRepository queueEntries;
  private final SessionRepository sessions;
  private final UserPreferencesRepository preferences;
  private final PresenceService presence;
  private final MatchingProperties matchingProperties;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional
  public MatchingStatusDto joinQueue(UUID userId, JoinQueueRequest request) {
    Criteria criteria = resolveCriteria(userId, request);
    Instant now = clock.instant();
    QueueEntry entry =
        new QueueEntry(
            UuidCreator.getTimeOrderedEpoch(),
            userId,
            criteria.topic(),
            criteria.difficulty(),
            criteria.language(),
            now,
            now);
    try {
      // Flush now so the partial unique index (invariant 1) rejects a double-join here,
      // not at commit time after the match attempt already ran.
      queueEntries.saveAndFlush(entry);
    } catch (DataIntegrityViolationException ex) {
      throw new AlreadyInQueueException();
    }

    // Checked AFTER the insert on purpose. If another transaction is matching this user's
    // previous entry into a session right now, the insert above blocks on the partial unique
    // index until that transaction commits — so this fresh statement is guaranteed to see the
    // new session. Checked before the insert, that window would let a user into two sessions.
    if (sessions.existsLiveForUser(userId)) {
      throw new AlreadyInSessionException();
    }
    // Joining proves the user is here; the maintenance sweep expires entries whose owner then
    // stops heartbeating (tab closed), so nobody gets matched with a ghost.
    presence.heartbeat(userId);

    lockTopic(entry.getTopic());
    Optional<UUID> sessionId = tryMatch(entry);
    return sessionId
        .map(id -> MatchingStatusDto.matched(QueueEntryDto.from(reload(entry)), id.toString()))
        .orElseGet(() -> waitingStatus(entry, now));
  }

  /** Invariant 6: conditional WAITING -> CANCELLED; losing the race to the matcher is normal. */
  @Transactional
  public void leaveQueue(UUID userId) {
    int updated =
        queueEntries.transitionForUser(userId, QueueStatus.WAITING, QueueStatus.CANCELLED);
    if (updated == 0) {
      // No WAITING entry: either never joined or just got matched. The client refetches
      // GET /matching/status and discovers which (invariant 5).
      throw new ResourceNotFoundException("No waiting queue entry to cancel");
    }
  }

  @Transactional(readOnly = true)
  public MatchingStatusDto status(UUID userId) {
    return queueEntries
        .findFirstByUserIdOrderByCreatedAtDesc(userId)
        .map(
            entry ->
                switch (entry.getStatus()) {
                  // [Java 21] switch expression: returns a value, arrows instead of
                  // break/fall-through, and the compiler enforces exhaustiveness over the
                  // enum. Java 8 equivalent: switch statement + mutable local + breaks.
                  case WAITING -> waitingStatus(entry, clock.instant());
                  case MATCHED -> matchedOrIdle(entry);
                  case EXPIRED -> MatchingStatusDto.expired(QueueEntryDto.from(entry));
                  case CANCELLED -> MatchingStatusDto.idle();
                })
        .orElseGet(MatchingStatusDto::idle);
  }

  /**
   * Live queue depth and typical wait per topic. Read-only and unlocked: it's a dashboard hint, a
   * number that is off by one for a few milliseconds hurts nobody.
   */
  @Transactional(readOnly = true)
  public QueueStatsDto queueStats() {
    Map<String, Long> waiting =
        queueEntries.countWaitingByTopic().stream()
            .collect(
                Collectors.toMap(
                    QueueEntryRepository.TopicCount::getTopic,
                    QueueEntryRepository.TopicCount::getWaiting));
    Map<String, Double> avgWait =
        queueEntries.averageWaitByTopicSince(clock.instant().minus(WAIT_STATS_WINDOW)).stream()
            .filter(row -> row.getAvgSeconds() != null)
            .collect(
                Collectors.toMap(
                    QueueEntryRepository.TopicWait::getTopic,
                    QueueEntryRepository.TopicWait::getAvgSeconds));
    // [Java 21] Stream.toList() (Java 16) returns an unmodifiable list directly.
    // Java 8 equivalent: .collect(Collectors.toList()).
    List<QueueStatsDto.TopicStats> topics =
        Arrays.stream(Topic.values())
            .map(
                topic ->
                    new QueueStatsDto.TopicStats(
                        topic,
                        waiting.getOrDefault(topic.name(), 0L),
                        Optional.ofNullable(avgWait.get(topic.name()))
                            .map(Math::round)
                            .orElse(null)))
            .toList();
    return new QueueStatsDto(topics);
  }

  /** Used by the session module to pick each candidate's question at their own difficulty. */
  @Transactional(readOnly = true)
  public Optional<Difficulty> requestedDifficulty(UUID userId, UUID sessionId) {
    return queueEntries
        .findByUserIdAndMatchedSessionId(userId, sessionId)
        .map(QueueEntry::getDifficulty);
  }

  // ==========================================================================================
  // PAIRING ENGINE CORE — design rationale in docs/PHASE2_MATCHING_WALKTHROUGH.md.
  // Preserves invariants 1 (exactly-once), 2 (no self-match / 24h rematch), 3 (sessions born
  // PENDING_ACCEPT). Always runs inside a transaction that already holds the topic's advisory
  // xact lock (see lockTopic): by the time we scan, every earlier same-topic join has
  // committed, so its entry is visible to us — that's what makes liveness deterministic.
  // ==========================================================================================
  private Optional<UUID> tryMatch(QueueEntry entry) {
    Instant now = clock.instant();
    Instant rematchCutoff = now.minus(REMATCH_WINDOW);
    SearchTier ownTier = tierOf(entry, now);
    // Accumulates ineligible rows; seeded with our own id so the native IN-list is never
    // empty. Without it, re-querying after a 24h-rematch skip returns the same row forever
    // (we hold its lock, and Postgres happily re-grants a lock we already own).
    List<UUID> excluded = new ArrayList<>();
    excluded.add(entry.getId());

    for (int attempts = 0; attempts < MAX_CANDIDATES_PER_JOIN; attempts++) {
      Optional<QueueEntry> found =
          queueEntries.lockBestCompatible(
              entry.getTopic().name(),
              entry.getDifficulty().name(),
              entry.getLanguage().name(),
              entry.getTopic().isLanguageAgnostic(),
              entry.getUserId(),
              ownTier.difficultyReach(),
              now.minus(matchingProperties.adjacentSearchAfter()),
              now.minus(matchingProperties.broadSearchAfter()),
              excluded);
      if (found.isEmpty()) {
        return Optional.empty(); // nobody compatible — stay WAITING
      }
      QueueEntry candidate = found.get();

      // Invariant 2: must run inside the locking tx — checking earlier would race with a
      // session being created for this same pair on another instance.
      if (sessions.existsPairingSince(entry.getUserId(), candidate.getUserId(), rematchCutoff)) {
        excluded.add(candidate.getId());
        continue;
      }

      // Session row first: queue_entries.matched_session_id has an FK onto sessions, and the
      // bulk updates below hit the database immediately. The session records the easier of
      // the two difficulties as its headline; each round's question still uses the
      // candidate's own requested difficulty (SessionService).
      UUID sessionId = UuidCreator.getTimeOrderedEpoch();
      sessions.saveAndFlush(
          new Session(
              sessionId,
              entry.getUserId(),
              candidate.getUserId(),
              entry.getTopic(),
              easier(entry.getDifficulty(), candidate.getDifficulty()),
              entry.getLanguage(),
              now.plus(matchingProperties.acceptWindow()),
              now));

      if (queueEntries.markMatchedIfWaiting(candidate.getId(), sessionId) == 0) {
        // Unreachable while we hold the candidate's row lock (FOR UPDATE above), but the
        // invariant-1 contract is to treat 0 rows as a lost race, not an error.
        sessions.delete(sessions.getReferenceById(sessionId));
        excluded.add(candidate.getId());
        continue;
      }
      if (queueEntries.markMatchedIfWaiting(entry.getId(), sessionId) == 0) {
        // Join/requeue: our row is uncommitted and invisible to others. Sweep retry: we hold
        // its row lock (lockIfWaiting). Either way nobody can have cancelled it — if this
        // fires an invariant broke, so roll back the whole transaction rather than guess.
        throw new IllegalStateException("Own queue entry left WAITING during match");
      }
      // Delivered AFTER_COMMIT (invariant 5): the WS frame must never outrun the data.
      events.publishEvent(new MatchFoundEvent(entry.getUserId(), candidate.getUserId(), sessionId));
      return Optional.of(sessionId);
    }
    return Optional.empty();
  }

  /**
   * Relaxation sweep step (Phase 3 stretch goal): re-run the locked selection for an entry that has
   * been waiting long enough to widen its search. Same lock order as joinQueue — topic lock, then
   * row locks — and every row lock is SKIP LOCKED, so there is no cycle to deadlock on.
   */
  @Transactional
  public void retryMatch(UUID entryId) {
    Optional<QueueEntry> snapshot = queueEntries.findById(entryId);
    if (snapshot.isEmpty() || snapshot.get().getStatus() != QueueStatus.WAITING) {
      return;
    }
    lockTopic(snapshot.get().getTopic());
    // Re-check under the lock: the snapshot may have been matched/cancelled since.
    queueEntries.lockIfWaiting(entryId).ifPresent(this::tryMatch);
  }

  @Transactional(readOnly = true)
  public List<UUID> findRetryCandidates() {
    return queueEntries.findRelaxedWaitingIdsInBusyTopics(
        clock.instant().minus(matchingProperties.adjacentSearchAfter()));
  }

  /**
   * Expires WAITING entries whose owner has gone away (no presence heartbeat past the grace period)
   * or that exceeded the max wait. Each expiry is the same conditional WAITING -> * update as
   * everything else, so an entry matched a moment ago simply isn't touched (invariant 6).
   *
   * @return number of entries expired
   */
  @Transactional
  public int expireAbandonedEntries() {
    Instant now = clock.instant();
    List<QueueEntry> candidates =
        queueEntries.findByStatusAndCreatedAtBefore(
            QueueStatus.WAITING, now.minus(matchingProperties.staleAfter()));
    if (candidates.isEmpty()) {
      return 0;
    }
    Set<UUID> online =
        presence.onlineAmong(candidates.stream().map(QueueEntry::getUserId).toList());
    Instant maxWaitCutoff = now.minus(matchingProperties.maxWait());
    int expired = 0;
    for (QueueEntry entry : candidates) {
      boolean abandoned = !online.contains(entry.getUserId());
      boolean overdue = entry.getCreatedAt().isBefore(maxWaitCutoff);
      if (abandoned || overdue) {
        expired += queueEntries.expireIfWaiting(entry.getId());
      }
    }
    return expired;
  }

  /**
   * Invariant 6: requeue = a fresh row carrying the original joinedAt (queue priority, and the
   * search reach already earned), never a resurrection of the old one. Joins the caller's
   * transaction so the session's death and the requeue commit atomically.
   */
  @Transactional
  public void requeueAfterSessionDeath(UUID userId, UUID deadSessionId) {
    Optional<QueueEntry> original =
        queueEntries.findByUserIdAndMatchedSessionId(userId, deadSessionId);
    if (original.isEmpty() || sessions.existsLiveForUser(userId)) {
      return;
    }
    UUID freshId = UuidCreator.getTimeOrderedEpoch();
    int inserted =
        queueEntries.insertWaitingIfAbsent(
            freshId,
            userId,
            original.get().getTopic().name(),
            original.get().getDifficulty().name(),
            original.get().getLanguage().name(),
            original.get().getJoinedAt(),
            clock.instant());
    if (inserted == 0) {
      return; // already back in the queue on their own
    }
    lockTopic(original.get().getTopic());
    queueEntries.findById(freshId).ifPresent(this::tryMatch);
  }

  SearchTier tierOf(QueueEntry entry, Instant now) {
    Duration waited = Duration.between(entry.getJoinedAt(), now);
    if (waited.compareTo(matchingProperties.broadSearchAfter()) >= 0) {
      return SearchTier.BROAD;
    }
    if (waited.compareTo(matchingProperties.adjacentSearchAfter()) >= 0) {
      return SearchTier.ADJACENT;
    }
    return SearchTier.EXACT;
  }

  private MatchingStatusDto waitingStatus(QueueEntry entry, Instant now) {
    SearchTier tier = tierOf(entry, now);
    Instant nextWideningAt =
        switch (tier) {
          case EXACT -> entry.getJoinedAt().plus(matchingProperties.adjacentSearchAfter());
          case ADJACENT -> entry.getJoinedAt().plus(matchingProperties.broadSearchAfter());
          case BROAD -> null;
        };
    return MatchingStatusDto.waiting(QueueEntryDto.from(entry), tier, nextWideningAt);
  }

  /**
   * A MATCHED entry means "match found" only while its session is live. Once the session is over
   * the user is simply idle again — otherwise the dashboard would show a stale match forever.
   */
  private MatchingStatusDto matchedOrIdle(QueueEntry entry) {
    return sessions
        .findById(entry.getMatchedSessionId())
        .filter(session -> session.getStatus().isLive())
        .map(
            session ->
                MatchingStatusDto.matched(QueueEntryDto.from(entry), session.getId().toString()))
        .orElseGet(MatchingStatusDto::idle);
  }

  /**
   * Advisory-lock key per topic. String.hashCode is specified by the JLS, so every API instance
   * computes the same key — enum hashCode is identity-based and differs per JVM. The prefix keeps
   * the key space apart from any other advisory locks the app might take later.
   */
  private void lockTopic(Topic topic) {
    queueEntries.advisoryXactLock(("matching-topic|" + topic.name()).hashCode());
  }

  private static Difficulty easier(Difficulty a, Difficulty b) {
    return a.compareTo(b) <= 0 ? a : b;
  }

  private QueueEntry reload(QueueEntry entry) {
    // The match path updates rows via bulk queries, so the managed instance is stale.
    return queueEntries.findById(entry.getId()).orElse(entry);
  }

  private Criteria resolveCriteria(UUID userId, JoinQueueRequest request) {
    JoinQueueRequest req = request == null ? JoinQueueRequest.empty() : request;
    if (req.topic() != null && req.difficulty() != null && req.language() != null) {
      return new Criteria(req.topic(), req.difficulty(), req.language());
    }
    UserPreferences saved =
        preferences.findById(userId).orElseThrow(IncompleteQueueCriteriaException::new);
    Topic topic = req.topic() != null ? req.topic() : saved.getTopic();
    Difficulty difficulty = req.difficulty() != null ? req.difficulty() : saved.getDifficulty();
    ProgrammingLanguage language = req.language() != null ? req.language() : saved.getLanguage();
    return new Criteria(topic, difficulty, language);
  }

  private record Criteria(Topic topic, Difficulty difficulty, ProgrammingLanguage language) {}
}
