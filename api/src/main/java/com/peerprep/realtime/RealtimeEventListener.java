package com.peerprep.realtime;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// [Spring] @TransactionalEventListener(AFTER_COMMIT) defers handling until the publishing
// transaction commits. Crucial here: notifying "match found" from inside the transaction
// would race the client's refetch against an uncommitted row (it would GET /matching/status
// and see... nothing). After commit, whatever the WS frame announces is queryable.
@Component
@RequiredArgsConstructor
public class RealtimeEventListener {

  private static final String EVENTS_DESTINATION = "/queue/events";

  private final SimpMessagingTemplate messagingTemplate;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onMatchFound(MatchFoundEvent event) {
    sendToBoth(
        event.userA(),
        event.userB(),
        new RealtimeEvent("MATCH_FOUND", event.sessionId().toString()));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onSessionLifecycle(SessionLifecycleEvent event) {
    sendToBoth(
        event.userA(),
        event.userB(),
        new RealtimeEvent("SESSION_" + event.newStatus(), event.sessionId().toString()));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onSessionActivity(SessionActivityEvent event) {
    RealtimeEvent payload = new RealtimeEvent(event.type(), event.sessionId().toString());
    for (UUID recipient : event.recipients()) {
      messagingTemplate.convertAndSendToUser(recipient.toString(), EVENTS_DESTINATION, payload);
    }
  }

  private void sendToBoth(UUID userA, UUID userB, RealtimeEvent event) {
    messagingTemplate.convertAndSendToUser(userA.toString(), EVENTS_DESTINATION, event);
    messagingTemplate.convertAndSendToUser(userB.toString(), EVENTS_DESTINATION, event);
  }
}
