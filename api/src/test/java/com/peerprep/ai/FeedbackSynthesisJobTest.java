package com.peerprep.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.feedback.FeedbackSummary;
import com.peerprep.feedback.FeedbackSummaryRepository;
import com.peerprep.feedback.SessionFeedback;
import com.peerprep.feedback.SessionFeedbackRepository;
import com.peerprep.feedback.SynthesisStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FeedbackSynthesisJobTest {

  private static final Instant NOW = Instant.parse("2026-06-12T12:00:00Z");

  @Mock private FeedbackSummaryRepository summaries;
  @Mock private SessionFeedbackRepository feedback;
  @Mock private FeedbackSynthesizer synthesizer;

  private FeedbackSynthesisJob job;
  private FeedbackSummary summary;
  private UUID sessionId;

  @BeforeEach
  void setUp() {
    job =
        new FeedbackSynthesisJob(
            summaries, feedback, synthesizer, Clock.fixed(NOW, ZoneOffset.UTC));
    sessionId = UuidCreator.getTimeOrderedEpoch();
    summary = new FeedbackSummary(sessionId, NOW);
    when(summaries.findTop10ByStatusOrderByUpdatedAtAsc(SynthesisStatus.PENDING))
        .thenReturn(List.of(summary));
    when(feedback.findBySessionId(sessionId))
        .thenReturn(
            List.of(
                new SessionFeedback(
                    UUID.randomUUID(), sessionId, UUID.randomUUID(), 5, "a", "b", NOW),
                new SessionFeedback(
                    UUID.randomUUID(), sessionId, UUID.randomUUID(), 4, "c", "d", NOW)));
  }

  @Test
  void synthesizePending_success_marksCompletedWithContent() {
    when(synthesizer.synthesize(any(), any()))
        .thenReturn(new SynthesizedFeedback("joint summary", "1. practice"));

    job.synthesizePending();

    assertThat(summary.getStatus()).isEqualTo(SynthesisStatus.COMPLETED);
    assertThat(summary.getSummary()).isEqualTo("joint summary");
    assertThat(summary.getActionItems()).isEqualTo("1. practice");
  }

  @Test
  void synthesizePending_failure_incrementsAttemptsButStaysPending() {
    when(synthesizer.synthesize(any(), any())).thenThrow(new RuntimeException("LLM down"));

    job.synthesizePending();

    assertThat(summary.getAttempts()).isEqualTo(1);
    assertThat(summary.getStatus()).isEqualTo(SynthesisStatus.PENDING);
  }

  @Test
  void synthesizePending_thirdFailure_parksAsSynthesisFailed() {
    when(synthesizer.synthesize(any(), any())).thenThrow(new RuntimeException("LLM down"));

    job.synthesizePending();
    job.synthesizePending();
    job.synthesizePending();

    assertThat(summary.getAttempts()).isEqualTo(3);
    assertThat(summary.getStatus()).isEqualTo(SynthesisStatus.SYNTHESIS_FAILED);
  }
}
