package com.peerprep.interview;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PadRepository extends JpaRepository<SessionPad, UUID> {

  Optional<SessionPad> findBySessionIdAndRound(UUID sessionId, int round);

  /** Lazily creates the empty version-0 pad; a concurrent creator makes this a harmless no-op. */
  @Modifying
  @Query(
      value =
          """
          insert into session_pads (id, session_id, round, content, version, updated_at)
          values (:id, :sessionId, :round, '', 0, :now)
          on conflict (session_id, round) do nothing
          """,
      nativeQuery = true)
  int createIfAbsent(
      @Param("id") UUID id,
      @Param("sessionId") UUID sessionId,
      @Param("round") int round,
      @Param("now") Instant now);

  /**
   * Optimistic write: succeeds only if nobody saved since the client's {@code baseVersion}. 0 rows
   * = stale client (e.g. the same candidate typing in two tabs) — the caller answers 409 and the
   * client reloads the latest content.
   */
  @Modifying(clearAutomatically = true)
  @Query(
      """
      update SessionPad p
         set p.content = :content,
             p.version = p.version + 1,
             p.updatedBy = :authorId,
             p.updatedAt = :now
       where p.sessionId = :sessionId
         and p.round = :round
         and p.version = :baseVersion
      """)
  int updateIfVersion(
      @Param("sessionId") UUID sessionId,
      @Param("round") int round,
      @Param("content") String content,
      @Param("baseVersion") long baseVersion,
      @Param("authorId") UUID authorId,
      @Param("now") Instant now);
}
