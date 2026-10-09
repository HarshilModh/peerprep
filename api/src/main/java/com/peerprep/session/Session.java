package com.peerprep.session;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/**
 * Created by the pairing engine in PENDING_ACCEPT. Status changes only through
 * SessionService.transition(...) (invariant 3); this class deliberately exposes no public status
 * setter.
 */
@Entity
@Table(name = "sessions")
@Getter
public class Session {

  public static final int ROUNDS = 2;

  @Id private UUID id;

  // Explicit names: Hibernate's snake_case strategy maps a trailing capital as "usera",
  // which would not match the user_a / user_b columns.
  @Column(name = "user_a", nullable = false)
  private UUID userA;

  @Column(name = "user_b", nullable = false)
  private UUID userB;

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
  private SessionStatus status;

  // [Spring/JPA] @Version = optimistic locking: every UPDATE adds "WHERE version = ?" and
  // bumps it. If two transactions race on the same row (e.g. accept vs. the expiry job),
  // the slower one gets OptimisticLockException instead of silently overwriting (invariant 3).
  @Version private long version;

  @Column(nullable = false)
  private Instant acceptDeadline;

  @Column(name = "user_a_accepted_at")
  private Instant userAAcceptedAt;

  @Column(name = "user_b_accepted_at")
  private Instant userBAcceptedAt;

  private Instant startedAt;

  private Instant endedAt;

  // Interview room (set when the session goes ACTIVE). Round 1: userA interviews userB;
  // round 2: roles swap. Not a status — invariant 3 only governs the status field.
  @Column(name = "round1_question_id")
  private UUID round1QuestionId;

  @Column(name = "round2_question_id")
  private UUID round2QuestionId;

  private Integer currentRound;

  private Instant roundStartedAt;

  @Column(nullable = false)
  private Instant createdAt;

  protected Session() {
    // JPA
  }

  public Session(
      UUID id,
      UUID userA,
      UUID userB,
      Topic topic,
      Difficulty difficulty,
      ProgrammingLanguage language,
      Instant acceptDeadline,
      Instant now) {
    this.id = id;
    this.userA = userA;
    this.userB = userB;
    this.topic = topic;
    this.difficulty = difficulty;
    this.language = language;
    this.status = SessionStatus.PENDING_ACCEPT;
    this.acceptDeadline = acceptDeadline;
    this.createdAt = now;
  }

  public boolean isParticipant(UUID userId) {
    return userA.equals(userId) || userB.equals(userId);
  }

  public UUID partnerOf(UUID userId) {
    return userA.equals(userId) ? userB : userA;
  }

  public boolean hasAccepted(UUID userId) {
    return userA.equals(userId) ? userAAcceptedAt != null : userBAcceptedAt != null;
  }

  public void recordAccept(UUID userId, Instant now) {
    if (userA.equals(userId)) {
      this.userAAcceptedAt = now;
    } else {
      this.userBAcceptedAt = now;
    }
  }

  public boolean bothAccepted() {
    return userAAcceptedAt != null && userBAcceptedAt != null;
  }

  public UUID candidateFor(int round) {
    return round == 1 ? userB : userA;
  }

  public UUID interviewerFor(int round) {
    return round == 1 ? userA : userB;
  }

  public UUID questionFor(int round) {
    return round == 1 ? round1QuestionId : round2QuestionId;
  }

  void startInterview(UUID round1Question, UUID round2Question, Instant now) {
    this.round1QuestionId = round1Question;
    this.round2QuestionId = round2Question;
    this.currentRound = 1;
    this.roundStartedAt = now;
  }

  void advanceRound(Instant now) {
    this.currentRound = currentRound + 1;
    this.roundStartedAt = now;
  }

  /** Only SessionService.transition(...) may call these. */
  void applyStatus(SessionStatus newStatus) {
    this.status = newStatus;
  }

  void markStarted(Instant now) {
    this.startedAt = now;
  }

  void markEnded(Instant now) {
    this.endedAt = now;
  }
}
