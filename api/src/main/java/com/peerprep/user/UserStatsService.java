package com.peerprep.user;

import com.peerprep.feedback.SessionFeedbackRepository;
import com.peerprep.session.SessionRepository;
import com.peerprep.session.SessionStatus;
import com.peerprep.user.dto.UserStatsDto;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserStatsService {

  private final SessionRepository sessions;
  private final SessionFeedbackRepository feedback;

  @Transactional(readOnly = true)
  public UserStatsDto statsFor(UUID userId) {
    return new UserStatsDto(
        sessions.countByStatusForUser(SessionStatus.COMPLETED, userId),
        feedback.averageRatingReceived(userId),
        feedback.countByAuthorId(userId));
  }
}
