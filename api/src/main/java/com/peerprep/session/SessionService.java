package com.peerprep.session;

import com.peerprep.common.exception.InvalidSessionTransitionException;
import com.peerprep.common.exception.ResourceNotFoundException;
import com.peerprep.interview.Question;
import com.peerprep.interview.QuestionService;
import com.peerprep.interview.dto.QuestionDto;
import com.peerprep.matching.MatchingService;
import com.peerprep.realtime.PresenceService;
import com.peerprep.realtime.SessionActivityEvent;
import com.peerprep.realtime.SessionLifecycleEvent;
import com.peerprep.session.dto.RoundDto;
import com.peerprep.session.dto.SessionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.User;
import com.peerprep.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

  private final SessionRepository sessions;
  private final UserRepository users;
  private final MatchingService matchingService;
  private final QuestionService questionService;
  private final PresenceService presenceService;
  private final SessionProperties sessionProperties;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional(readOnly = true)
  public SessionDto get(UUID sessionId, UUID viewerId) {
    return toDto(loadForParticipant(sessionId, viewerId), viewerId);
  }

  @Transactional(readOnly = true)
  public List<SessionDto> history(UUID viewerId, int page, int size) {
    List<Session> found =
        sessions
            .findAllForUser(
                viewerId,
                PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Direction.DESC, "createdAt")))
            .getContent();
    return toDtos(found, viewerId);
  }

  @Transactional
  public SessionDto accept(UUID sessionId, UUID userId) {
    Session session = loadForParticipant(sessionId, userId);
    Instant now = clock.instant();
    if (session.getStatus() != SessionStatus.PENDING_ACCEPT) {
      throw new InvalidSessionTransitionException("Session is no longer awaiting acceptance");
    }
    if (now.isAfter(session.getAcceptDeadline())) {
      // Server-authoritative (invariant 4): the expiry job will sweep this row; clients
      // never decide expiry, they just learn they were too late.
      throw new InvalidSessionTransitionException("Accept window has expired");
    }
    session.recordAccept(userId, now);
    if (session.bothAccepted()) {
      transition(session, SessionStatus.ACTIVE, now);
    }
    return toDto(session, userId);
  }

  @Transactional
  public SessionDto decline(UUID sessionId, UUID userId) {
    Session session = loadForParticipant(sessionId, userId);
    if (session.getStatus() != SessionStatus.PENDING_ACCEPT) {
      throw new InvalidSessionTransitionException("Session is no longer awaiting acceptance");
    }
    transition(session, SessionStatus.CANCELLED, clock.instant());
    // Invariant 6: the non-offending partner goes back in line; the decliner does not.
    matchingService.requeueAfterSessionDeath(session.partnerOf(userId), session.getId());
    return toDto(session, userId);
  }

  @Transactional
  public SessionDto complete(UUID sessionId, UUID userId) {
    Session session = loadForParticipant(sessionId, userId);
    transition(session, SessionStatus.COMPLETED, clock.instant());
    return toDto(session, userId);
  }

  /**
   * Swap interviewer and candidate. Idempotent on the last round: both partners pressing "swap" at
   * once is expected, not an error. A truly simultaneous double-press is settled by @Version — the
   * loser gets a 409 and simply refetches.
   */
  @Transactional
  public SessionDto startNextRound(UUID sessionId, UUID userId) {
    Session session = loadForParticipant(sessionId, userId);
    if (session.getStatus() != SessionStatus.ACTIVE) {
      throw new InvalidSessionTransitionException("Rounds only change while the session is live");
    }
    if (session.getCurrentRound() < Session.ROUNDS) {
      session.advanceRound(clock.instant());
      events.publishEvent(
          new SessionActivityEvent(
              session.getId(),
              List.of(session.getUserA(), session.getUserB()),
              "SESSION_ROUND_STARTED"));
    }
    return toDto(session, userId);
  }

  /**
   * The single gate for status changes (invariant 3). Everything else — accept bookkeeping,
   * question assignment, requeues, timestamps — hangs off the transition happening legally.
   */
  void transition(Session session, SessionStatus target, Instant now) {
    if (!session.getStatus().canTransitionTo(target)) {
      throw new InvalidSessionTransitionException(
          "Illegal transition " + session.getStatus() + " -> " + target);
    }
    session.applyStatus(target);
    switch (target) {
      case ACTIVE -> {
        session.markStarted(now);
        startInterview(session, now);
      }
      case COMPLETED, CANCELLED, NO_SHOW -> session.markEnded(now);
      case PENDING_ACCEPT -> throw new IllegalStateException("unreachable");
    }
    events.publishEvent(
        new SessionLifecycleEvent(session.getId(), session.getUserA(), session.getUserB(), target));
  }

  /**
   * Picks each candidate's question at the difficulty THEY asked for — with search widening, the
   * two partners may have queued at different levels. Assigned at activation rather than at match
   * time so the pairing transaction stays as short as possible.
   */
  private void startInterview(Session session, Instant now) {
    UUID first = pickQuestion(session, 1, null);
    UUID second = pickQuestion(session, 2, first);
    session.startInterview(first, second, now);
  }

  private UUID pickQuestion(Session session, int round, UUID excludeId) {
    UUID candidate = session.candidateFor(round);
    Difficulty difficulty =
        matchingService
            .requestedDifficulty(candidate, session.getId())
            .orElse(session.getDifficulty());
    return questionService
        .pickFor(session.getTopic(), difficulty, candidate, excludeId)
        .orElse(null);
  }

  /** Scan step for the expiry job; the job calls expireOne per id so each gets its own tx. */
  @Transactional(readOnly = true)
  public List<UUID> findOverdueSessionIds() {
    return sessions.findIdsByStatusAndAcceptDeadlineBefore(
        SessionStatus.PENDING_ACCEPT, clock.instant());
  }

  @Transactional
  public void expireOne(UUID sessionId) {
    Session session =
        sessions.findById(sessionId).orElseThrow(() -> new ResourceNotFoundException("gone"));
    if (session.getStatus() != SessionStatus.PENDING_ACCEPT
        || clock.instant().isBefore(session.getAcceptDeadline())) {
      return; // resolved between the scan and now
    }
    transition(session, SessionStatus.NO_SHOW, clock.instant());
    // Invariant 6: whoever accepted in time is non-offending and goes back in line.
    for (UUID userId : List.of(session.getUserA(), session.getUserB())) {
      if (session.hasAccepted(userId)) {
        matchingService.requeueAfterSessionDeath(userId, session.getId());
      }
    }
  }

  private Session loadForParticipant(UUID sessionId, UUID viewerId) {
    Session session =
        sessions
            .findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
    if (!session.isParticipant(viewerId)) {
      // 404, not 403: don't reveal that someone else's session id exists.
      throw new ResourceNotFoundException("Session not found");
    }
    return session;
  }

  private SessionDto toDto(Session session, UUID viewerId) {
    return toDtos(List.of(session), viewerId).get(0);
  }

  /**
   * Batched: one query for partner names, one for questions and one Redis MGET for presence,
   * however many sessions are on the page (history used to do N of each).
   */
  private List<SessionDto> toDtos(List<Session> page, UUID viewerId) {
    Set<UUID> partnerIds =
        page.stream().map(s -> s.partnerOf(viewerId)).collect(Collectors.toSet());
    Map<UUID, String> names =
        users.findAllById(partnerIds).stream()
            .collect(Collectors.toMap(User::getId, User::getDisplayName));
    Set<UUID> online = presenceService.onlineAmong(partnerIds);
    Set<UUID> questionIds = new HashSet<>();
    for (Session s : page) {
      questionIds.add(s.getRound1QuestionId());
      questionIds.add(s.getRound2QuestionId());
    }
    questionIds.remove(null);
    Map<UUID, Question> bank = questionService.findAllById(questionIds);
    long roundSeconds = sessionProperties.roundDuration().toSeconds();

    return page.stream()
        .map(
            s -> {
              UUID partnerId = s.partnerOf(viewerId);
              return SessionDto.from(
                  s,
                  viewerId,
                  names.getOrDefault(partnerId, "Deleted user"),
                  online.contains(partnerId),
                  roundSeconds,
                  rounds(s, viewerId, bank));
            })
        .toList();
  }

  private List<RoundDto> rounds(Session session, UUID viewerId, Map<UUID, Question> bank) {
    if (session.getCurrentRound() == null) {
      return List.of(); // never went ACTIVE
    }
    List<RoundDto> result = new ArrayList<>();
    for (int round = 1; round <= Session.ROUNDS; round++) {
      boolean youAreCandidate = session.candidateFor(round).equals(viewerId);
      result.add(
          new RoundDto(
              round, youAreCandidate, questionView(session, round, youAreCandidate, bank)));
    }
    return result;
  }

  /**
   * Reveal policy. The interviewer always sees the full script (prompt, hints, rubric, follow-ups)
   * — including for the round they'll interview next, so they can prepare. The candidate sees only
   * the prompt of the live round and nothing of their own upcoming round. Everything opens up once
   * a round is over or the session has ended, for the post-interview review.
   */
  private QuestionDto questionView(
      Session session, int round, boolean viewerIsCandidate, Map<UUID, Question> bank) {
    Question question = bank.get(session.questionFor(round));
    if (question == null) {
      return null;
    }
    boolean over = session.getStatus() != SessionStatus.ACTIVE;
    int current = Objects.requireNonNull(session.getCurrentRound());
    if (over || !viewerIsCandidate || round < current) {
      return QuestionDto.full(question);
    }
    return round == current ? QuestionDto.promptOnly(question) : null;
  }
}
