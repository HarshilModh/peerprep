package com.peerprep.feedback;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.common.exception.InvalidSessionTransitionException;
import com.peerprep.common.exception.ResourceNotFoundException;
import com.peerprep.feedback.dto.FeedbackViewDto;
import com.peerprep.feedback.dto.SubmitFeedbackRequest;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
import com.peerprep.session.SessionStatus;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FeedbackService {

  private final SessionFeedbackRepository feedback;
  private final FeedbackSummaryRepository summaries;
  private final SessionRepository sessions;
  private final Clock clock;

  @Transactional
  public void submit(UUID sessionId, UUID authorId, SubmitFeedbackRequest request) {
    Session session = loadForParticipant(sessionId, authorId);
    if (session.getStatus() != SessionStatus.COMPLETED) {
      throw new InvalidSessionTransitionException("Feedback opens once the session is completed");
    }
    if (feedback.existsBySessionIdAndAuthorId(sessionId, authorId)) {
      throw new FeedbackAlreadySubmittedException();
    }
    feedback.save(
        new SessionFeedback(
            UuidCreator.getTimeOrderedEpoch(),
            sessionId,
            authorId,
            request.rating(),
            request.strengths(),
            request.improvements(),
            clock.instant()));
    // Second submission completes the exchange and queues AI synthesis (PENDING row is
    // picked up by the ShedLock job — never synthesized inline on the request thread).
    if (feedback.countBySessionId(sessionId) == 2 && !summaries.existsById(sessionId)) {
      summaries.save(new FeedbackSummary(sessionId, clock.instant()));
    }
  }

  @Transactional(readOnly = true)
  public FeedbackViewDto view(UUID sessionId, UUID viewerId) {
    Session session = loadForParticipant(sessionId, viewerId);
    boolean youSubmitted = feedback.existsBySessionIdAndAuthorId(sessionId, viewerId);
    Optional<SessionFeedback> partnerFeedback =
        feedback.findBySessionIdAndAuthorId(sessionId, session.partnerOf(viewerId));
    boolean bothSubmitted = youSubmitted && partnerFeedback.isPresent();

    FeedbackViewDto.ReceivedFeedback received =
        bothSubmitted
            ? partnerFeedback
                .map(
                    f ->
                        new FeedbackViewDto.ReceivedFeedback(
                            f.getRating(), f.getStrengths(), f.getImprovements()))
                .orElse(null)
            : null;
    Optional<FeedbackSummary> summary = summaries.findById(sessionId);
    return new FeedbackViewDto(
        youSubmitted,
        partnerFeedback.isPresent(),
        received,
        summary.map(FeedbackSummary::getStatus).orElse(null),
        summary.map(FeedbackSummary::getSummary).orElse(null),
        summary.map(FeedbackSummary::getActionItems).orElse(null));
  }

  private Session loadForParticipant(UUID sessionId, UUID viewerId) {
    Session session =
        sessions
            .findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
    if (!session.isParticipant(viewerId)) {
      throw new ResourceNotFoundException("Session not found");
    }
    return session;
  }

  public static class FeedbackAlreadySubmittedException
      extends com.peerprep.common.exception.PeerPrepException {
    public FeedbackAlreadySubmittedException() {
      super(HttpStatus.CONFLICT, "Feedback already submitted for this session");
    }
  }
}
