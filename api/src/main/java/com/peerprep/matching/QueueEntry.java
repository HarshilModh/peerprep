package com.peerprep.matching;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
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
 * Criteria are snapshotted from the user's preferences at join time, so the matcher never joins
 * against user_preferences (whose row could change mid-transaction).
 *
 * <p>Deliberately no status setter: WAITING -> * transitions happen only through conditional bulk
 * updates ("... where status = 'WAITING'") so the database arbitrates races (invariant 1).
 */
@Entity
@Table(name = "queue_entries")
@Getter
public class QueueEntry {

  @Id private UUID id;

  @Column(nullable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Topic topic;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Difficulty difficulty;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ProgrammingLanguage language;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private QueueStatus status;

  /** Queue priority; carried over to the fresh entry on requeue (invariant 6). */
  @Column(nullable = false)
  private Instant joinedAt;

  private UUID matchedSessionId;

  @Column(nullable = false)
  private Instant createdAt;

  protected QueueEntry() {
    // JPA
  }

  public QueueEntry(
      UUID id,
      UUID userId,
      Topic topic,
      Difficulty difficulty,
      ProgrammingLanguage language,
      Instant joinedAt,
      Instant now) {
    this.id = id;
    this.userId = userId;
    this.topic = topic;
    this.difficulty = difficulty;
    this.language = language;
    this.status = QueueStatus.WAITING;
    this.joinedAt = joinedAt;
    this.createdAt = now;
  }
}
