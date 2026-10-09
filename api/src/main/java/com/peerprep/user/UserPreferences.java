package com.peerprep.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;
import lombok.Getter;

/** Matchmaking defaults for a user; keyed by the user's id (one row per user). */
@Entity
@Table(name = "user_preferences")
@Getter
public class UserPreferences {

  @Id private UUID userId;

  // [Spring/JPA] EnumType.STRING stores the enum constant name as text ("MEDIUM"), matching
  // the CLAUDE.md convention. The default (ORDINAL) stores the position number, which breaks
  // silently if enum constants are ever reordered.
  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Topic topic;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Difficulty difficulty;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ProgrammingLanguage language;

  @Column(nullable = false)
  private String timezone;

  @Column(nullable = false)
  private LocalTime windowStart;

  @Column(nullable = false)
  private LocalTime windowEnd;

  @Column(nullable = false)
  private Instant updatedAt;

  protected UserPreferences() {
    // JPA
  }

  public UserPreferences(
      UUID userId,
      Topic topic,
      Difficulty difficulty,
      ProgrammingLanguage language,
      String timezone,
      LocalTime windowStart,
      LocalTime windowEnd,
      Instant now) {
    this.userId = userId;
    this.topic = topic;
    this.difficulty = difficulty;
    this.language = language;
    this.timezone = timezone;
    this.windowStart = windowStart;
    this.windowEnd = windowEnd;
    this.updatedAt = now;
  }

  public void update(
      Topic topic,
      Difficulty difficulty,
      ProgrammingLanguage language,
      String timezone,
      LocalTime windowStart,
      LocalTime windowEnd,
      Instant now) {
    this.topic = topic;
    this.difficulty = difficulty;
    this.language = language;
    this.timezone = timezone;
    this.windowStart = windowStart;
    this.windowEnd = windowEnd;
    this.updatedAt = now;
  }
}
