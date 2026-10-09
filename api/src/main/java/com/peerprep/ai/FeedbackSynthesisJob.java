package com.peerprep.ai;

import com.peerprep.feedback.FeedbackSummary;
import com.peerprep.feedback.FeedbackSummaryRepository;
import com.peerprep.feedback.SessionFeedback;
import com.peerprep.feedback.SessionFeedbackRepository;
import com.peerprep.feedback.SynthesisStatus;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Async synthesis, decoupled from the request path: failures retry up to {@link
 * FeedbackSummary#MAX_ATTEMPTS} times, then the row parks as SYNTHESIS_FAILED. AI being down never
 * blocks the human feedback exchange.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeedbackSynthesisJob {

  private final FeedbackSummaryRepository summaries;
  private final SessionFeedbackRepository feedback;
  private final FeedbackSynthesizer synthesizer;
  private final Clock clock;

  @Scheduled(fixedDelayString = "PT30S")
  @SchedulerLock(name = "feedback-synthesis", lockAtMostFor = "PT5M", lockAtLeastFor = "PT10S")
  @Transactional
  public void synthesizePending() {
    for (FeedbackSummary summary :
        summaries.findTop10ByStatusOrderByUpdatedAtAsc(SynthesisStatus.PENDING)) {
      List<SessionFeedback> pair = feedback.findBySessionId(summary.getSessionId());
      if (pair.size() != 2) {
        summary.recordFailure(clock.instant()); // shouldn't happen; don't retry forever
        continue;
      }
      try {
        SynthesizedFeedback result = synthesizer.synthesize(pair.get(0), pair.get(1));
        summary.complete(result.summary(), result.actionItems(), clock.instant());
      } catch (Exception ex) {
        summary.recordFailure(clock.instant());
        log.warn(
            "Feedback synthesis failed for session {} (attempt {}): {}",
            summary.getSessionId(),
            summary.getAttempts(),
            ex.getMessage());
      }
    }
  }
}
