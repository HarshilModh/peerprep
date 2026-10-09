package com.peerprep.session.dto;

import com.peerprep.session.Session;
import com.peerprep.session.SessionStatus;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Shaped from the requesting participant's point of view (you vs. partner).
 *
 * @param yourRole INTERVIEWER or CANDIDATE in the current round; null outside ACTIVE
 * @param rounds empty until the session has been ACTIVE
 */
public record SessionDto(
    String id,
    String partnerId,
    String partnerDisplayName,
    Topic topic,
    Difficulty difficulty,
    ProgrammingLanguage language,
    SessionStatus status,
    Instant acceptDeadline,
    boolean youAccepted,
    boolean partnerAccepted,
    boolean partnerOnline,
    Instant startedAt,
    Instant endedAt,
    Instant createdAt,
    Integer currentRound,
    Instant roundStartedAt,
    long roundDurationSeconds,
    Role yourRole,
    List<RoundDto> rounds) {

  public enum Role {
    INTERVIEWER,
    CANDIDATE
  }

  public static SessionDto from(
      Session session,
      UUID viewerId,
      String partnerDisplayName,
      boolean partnerOnline,
      long roundDurationSeconds,
      List<RoundDto> rounds) {
    UUID partnerId = session.partnerOf(viewerId);
    Role role = null;
    if (session.getStatus() == SessionStatus.ACTIVE && session.getCurrentRound() != null) {
      role =
          session.candidateFor(session.getCurrentRound()).equals(viewerId)
              ? Role.CANDIDATE
              : Role.INTERVIEWER;
    }
    return new SessionDto(
        session.getId().toString(),
        partnerId.toString(),
        partnerDisplayName,
        session.getTopic(),
        session.getDifficulty(),
        session.getLanguage(),
        session.getStatus(),
        session.getAcceptDeadline(),
        session.hasAccepted(viewerId),
        session.hasAccepted(partnerId),
        partnerOnline,
        session.getStartedAt(),
        session.getEndedAt(),
        session.getCreatedAt(),
        session.getCurrentRound(),
        session.getRoundStartedAt(),
        roundDurationSeconds,
        role,
        rounds);
  }
}
