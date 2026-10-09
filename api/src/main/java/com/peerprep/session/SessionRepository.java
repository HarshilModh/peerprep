package com.peerprep.session;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionRepository extends JpaRepository<Session, UUID> {

  @Query("select s.id from Session s where s.status = :status and s.acceptDeadline < :cutoff")
  java.util.List<UUID> findIdsByStatusAndAcceptDeadlineBefore(
      @Param("status") SessionStatus status, @Param("cutoff") Instant cutoff);

  @Query("select s from Session s where s.userA = :userId or s.userB = :userId")
  Page<Session> findAllForUser(@Param("userId") UUID userId, Pageable pageable);

  @Query(
      """
      select count(s) from Session s
       where s.status = :status and (s.userA = :userId or s.userB = :userId)
      """)
  long countByStatusForUser(@Param("status") SessionStatus status, @Param("userId") UUID userId);

  @Query(
      """
      select count(s) > 0
        from Session s
       where s.status in (com.peerprep.session.SessionStatus.PENDING_ACCEPT,
                          com.peerprep.session.SessionStatus.ACTIVE)
         and (s.userA = :userId or s.userB = :userId)
      """)
  boolean existsLiveForUser(@Param("userId") UUID userId);

  /** Invariant 2: call this inside the locking match transaction, never before it. */
  @Query(
      """
      select count(s) > 0
        from Session s
       where s.createdAt >= :since
         and ((s.userA = :a and s.userB = :b) or (s.userA = :b and s.userB = :a))
      """)
  boolean existsPairingSince(@Param("a") UUID a, @Param("b") UUID b, @Param("since") Instant since);
}
