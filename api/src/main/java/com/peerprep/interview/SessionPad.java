package com.peerprep.interview;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/**
 * The candidate's scratch space for one round (code, SQL, a design sketch, STAR notes). No setters:
 * rows are created and changed only through PadRepository's conditional statements, so the database
 * arbitrates concurrent writers (same idea as the queue's WAITING guard).
 */
@Entity
@Table(name = "session_pads")
@Getter
public class SessionPad {

  @Id private UUID id;

  @Column(nullable = false)
  private UUID sessionId;

  @Column(nullable = false)
  private int round;

  @Column(nullable = false)
  private String content;

  @Column(nullable = false)
  private long version;

  private UUID updatedBy;

  @Column(nullable = false)
  private Instant updatedAt;

  protected SessionPad() {
    // JPA
  }
}
