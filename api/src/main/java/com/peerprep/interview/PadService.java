package com.peerprep.interview;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.common.exception.PeerPrepException;
import com.peerprep.common.exception.ResourceNotFoundException;
import com.peerprep.interview.dto.PadDto;
import com.peerprep.interview.dto.UpdatePadRequest;
import com.peerprep.realtime.SessionActivityEvent;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
import com.peerprep.session.SessionStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared pad, single-writer by design: only the round's candidate types, the interviewer watches.
 * That sidesteps real-time merge (OT/CRDT) entirely — conflicts can only come from the same person
 * in two tabs, and a version check handles those.
 */
@Service
@RequiredArgsConstructor
public class PadService {

  private final PadRepository pads;
  private final SessionRepository sessions;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional(readOnly = true)
  public PadDto get(UUID sessionId, int round, UUID viewerId) {
    Session session = loadForParticipant(sessionId, viewerId);
    requireValidRound(round);
    boolean editable = isEditableBy(session, round, viewerId);
    return pads.findBySessionIdAndRound(sessionId, round)
        .map(
            pad ->
                new PadDto(round, pad.getContent(), pad.getVersion(), pad.getUpdatedAt(), editable))
        .orElseGet(() -> new PadDto(round, "", 0, null, editable));
  }

  @Transactional
  public PadDto update(UUID sessionId, int round, UUID authorId, UpdatePadRequest request) {
    Session session = loadForParticipant(sessionId, authorId);
    requireValidRound(round);
    if (!isEditableBy(session, round, authorId)) {
      throw new PadNotEditableException();
    }
    Instant now = clock.instant();
    pads.createIfAbsent(UuidCreator.getTimeOrderedEpoch(), sessionId, round, now);
    int updated =
        pads.updateIfVersion(
            sessionId, round, request.content(), request.baseVersion(), authorId, now);
    if (updated == 0) {
      throw new PadVersionConflictException();
    }
    // Only the interviewer needs a nudge; the author already has what they typed.
    events.publishEvent(
        new SessionActivityEvent(sessionId, List.of(session.interviewerFor(round)), "PAD_UPDATED"));
    SessionPad saved = pads.findBySessionIdAndRound(sessionId, round).orElseThrow();
    return new PadDto(round, saved.getContent(), saved.getVersion(), saved.getUpdatedAt(), true);
  }

  private boolean isEditableBy(Session session, int round, UUID userId) {
    return session.getStatus() == SessionStatus.ACTIVE
        && session.getCurrentRound() != null
        && session.getCurrentRound() == round
        && session.candidateFor(round).equals(userId);
  }

  private void requireValidRound(int round) {
    if (round < 1 || round > Session.ROUNDS) {
      throw new ResourceNotFoundException("No such round");
    }
  }

  private Session loadForParticipant(UUID sessionId, UUID viewerId) {
    Session session =
        sessions
            .findById(sessionId)
            .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
    if (!session.isParticipant(viewerId)) {
      throw new ResourceNotFoundException("Session not found");
    }
    return session;
  }

  public static class PadNotEditableException extends PeerPrepException {
    public PadNotEditableException() {
      super(HttpStatus.FORBIDDEN, "Only this round's candidate can edit the pad while it is live");
    }
  }

  public static class PadVersionConflictException extends PeerPrepException {
    public PadVersionConflictException() {
      super(HttpStatus.CONFLICT, "The pad changed since you loaded it — reload the latest version");
    }
  }
}
