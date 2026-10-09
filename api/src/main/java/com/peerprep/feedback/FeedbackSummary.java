package com.peerprep.feedback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/**
 * AI synthesis state per session. Created PENDING when the second feedback lands; a ShedLock job
 * retries failures up to 3 times, then parks the row as SYNTHESIS_FAILED — the human feedback flow
 * never blocks on AI availability (CLAUDE.md AI section).
 */
@Entity
@Table(name = "feedback_summaries")
@Getter
public class FeedbackSummary {

  public static final int MAX_ATTEMPTS = 3;

  @Id private UUID sessionId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private SynthesisStatus status;

  @Column(nullable = false)
  private int attempts;

  private String summary;

  private String actionItems;

  @Column(nullable = false)
  private Instant updatedAt;

  protected FeedbackSummary() {
    // JPA
  }

  public FeedbackSummary(UUID sessionId, Instant now) {
    this.sessionId = sessionId;
    this.status = SynthesisStatus.PENDING;
    this.attempts = 0;
    this.updatedAt = now;
  }

  public void complete(String summary, String actionItems, Instant now) {
    this.summary = summary;
    this.actionItems = actionItems;
    this.status = SynthesisStatus.COMPLETED;
    this.updatedAt = now;
  }

  public void recordFailure(Instant now) {
    this.attempts++;
    if (this.attempts >= MAX_ATTEMPTS) {
      this.status = SynthesisStatus.SYNTHESIS_FAILED;
    }
    this.updatedAt = now;
  }
}
