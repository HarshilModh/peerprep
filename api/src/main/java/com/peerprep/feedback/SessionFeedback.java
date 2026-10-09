package com.peerprep.feedback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/** One row per participant per session; the (session_id, author_id) unique key enforces it. */
@Entity
@Table(name = "session_feedback")
@Getter
public class SessionFeedback {

  @Id private UUID id;

  @Column(nullable = false)
  private UUID sessionId;

  @Column(nullable = false)
  private UUID authorId;

  @Column(nullable = false)
  private int rating;

  @Column(nullable = false)
  private String strengths;

  @Column(nullable = false)
  private String improvements;

  @Column(nullable = false)
  private Instant createdAt;

  protected SessionFeedback() {
    // JPA
  }

  public SessionFeedback(
      UUID id,
      UUID sessionId,
      UUID authorId,
      int rating,
      String strengths,
      String improvements,
      Instant now) {
    this.id = id;
    this.sessionId = sessionId;
    this.authorId = authorId;
    this.rating = rating;
    this.strengths = strengths;
    this.improvements = improvements;
    this.createdAt = now;
  }
}
