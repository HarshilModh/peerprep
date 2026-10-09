package com.peerprep.matching;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Invariant 4: queue expiry and search widening are server-authoritative. ShedLock keeps multiple
 * API instances from doing the same sweep twice — an optimisation only: correctness never depends
 * on it, because every step is a conditional update or a locked selection.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueueMaintenanceJob {

  private final MatchingService matchingService;

  // The loop lives here, not in MatchingService: @Transactional only applies through the
  // Spring proxy, so retryMatch must be called from another bean to get one transaction (and
  // one short-lived topic lock) per entry instead of one giant transaction for the sweep.
  @Scheduled(fixedDelayString = "${peerprep.matching.sweep-interval:PT5S}")
  @SchedulerLock(name = "queue-maintenance", lockAtLeastFor = "PT1S")
  public void sweep() {
    // Expire first so the widening pass below never pairs someone with a ghost.
    int expired = matchingService.expireAbandonedEntries();
    if (expired > 0) {
      log.info("Expired {} abandoned queue entries", expired);
    }
    for (UUID entryId : matchingService.findRetryCandidates()) {
      matchingService.retryMatch(entryId);
    }
  }
}
