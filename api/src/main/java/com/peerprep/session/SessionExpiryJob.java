package com.peerprep.session;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Invariant 4: timeouts are server-authoritative; only this sweep expires accept windows. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionExpiryJob {

  private final SessionService sessionService;

  // The loop lives here, not in SessionService: @Transactional only applies through the
  // Spring proxy, so expireOne must be called from another bean to get its own transaction
  // per session (one optimistic-lock loser must not roll back the whole sweep).
  @Scheduled(fixedDelayString = "PT5S")
  @SchedulerLock(name = "expire-pending-sessions", lockAtLeastFor = "PT2S")
  public void expirePendingSessions() {
    for (UUID sessionId : sessionService.findOverdueSessionIds()) {
      try {
        sessionService.expireOne(sessionId);
      } catch (ObjectOptimisticLockingFailureException ex) {
        // Lost to a concurrent accept that activated the session — the optimistic lock
        // doing its job. The next sweep re-checks.
        log.debug("Skipped expiring session {}: concurrent update", sessionId);
      }
    }
  }
}
