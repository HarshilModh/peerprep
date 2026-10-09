package com.peerprep.feedback;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionFeedbackRepository extends JpaRepository<SessionFeedback, UUID> {

  List<SessionFeedback> findBySessionId(UUID sessionId);

  Optional<SessionFeedback> findBySessionIdAndAuthorId(UUID sessionId, UUID authorId);

  boolean existsBySessionIdAndAuthorId(UUID sessionId, UUID authorId);

  long countBySessionId(UUID sessionId);

  /** Average rating this user has received (feedback on their sessions written by partners). */
  @Query(
      """
      select avg(f.rating)
        from SessionFeedback f, com.peerprep.session.Session s
       where f.sessionId = s.id
         and f.authorId <> :userId
         and (s.userA = :userId or s.userB = :userId)
      """)
  Double averageRatingReceived(@Param("userId") UUID userId);

  long countByAuthorId(UUID authorId);
}
