package com.peerprep.interview;

import com.peerprep.user.Difficulty;
import com.peerprep.user.Topic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Getter;

/** Seeded by Flyway (V6); read-only from the application's point of view. */
@Entity
@Table(name = "questions")
@Getter
public class Question {

  @Id private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Topic topic;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Difficulty difficulty;

  @Column(nullable = false)
  private String title;

  @Column(nullable = false)
  private String prompt;

  @Column(nullable = false)
  private String hints;

  @Column(nullable = false)
  private String rubric;

  @Column(nullable = false)
  private String followUps;

  @Column(nullable = false)
  private Instant createdAt;

  protected Question() {
    // JPA
  }

  public List<String> hintList() {
    return splitLines(hints);
  }

  public List<String> rubricList() {
    return splitLines(rubric);
  }

  public List<String> followUpList() {
    return splitLines(followUps);
  }

  private static List<String> splitLines(String text) {
    // [Java 21] String.lines() (Java 11) streams the lines without regex; isBlank()/strip()
    // (Java 11) are Unicode-aware trim/empty checks. Java 8: text.split("\\R") + trim().
    return text.lines().map(String::strip).filter(line -> !line.isBlank()).toList();
  }
}
