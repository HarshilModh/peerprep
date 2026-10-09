package com.peerprep.session;

import static com.peerprep.session.SessionStatus.ACTIVE;
import static com.peerprep.session.SessionStatus.CANCELLED;
import static com.peerprep.session.SessionStatus.COMPLETED;
import static com.peerprep.session.SessionStatus.NO_SHOW;
import static com.peerprep.session.SessionStatus.PENDING_ACCEPT;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessionStatusTest {

  @Test
  void canTransitionTo_fromPendingAccept_allowsActiveCancelledNoShow() {
    assertThat(PENDING_ACCEPT.canTransitionTo(ACTIVE)).isTrue();
    assertThat(PENDING_ACCEPT.canTransitionTo(CANCELLED)).isTrue();
    assertThat(PENDING_ACCEPT.canTransitionTo(NO_SHOW)).isTrue();
    assertThat(PENDING_ACCEPT.canTransitionTo(COMPLETED)).isFalse();
  }

  @Test
  void canTransitionTo_fromActive_allowsCompletedAndCancelledOnly() {
    assertThat(ACTIVE.canTransitionTo(COMPLETED)).isTrue();
    assertThat(ACTIVE.canTransitionTo(CANCELLED)).isTrue();
    assertThat(ACTIVE.canTransitionTo(NO_SHOW)).isFalse();
    assertThat(ACTIVE.canTransitionTo(PENDING_ACCEPT)).isFalse();
  }

  @Test
  void canTransitionTo_fromTerminalStates_allowsNothing() {
    for (SessionStatus terminal : new SessionStatus[] {COMPLETED, CANCELLED, NO_SHOW}) {
      for (SessionStatus target : SessionStatus.values()) {
        assertThat(terminal.canTransitionTo(target))
            .as("%s -> %s must be illegal", terminal, target)
            .isFalse();
      }
    }
  }

  @Test
  void isLive_onlyForPendingAcceptAndActive() {
    assertThat(PENDING_ACCEPT.isLive()).isTrue();
    assertThat(ACTIVE.isLive()).isTrue();
    assertThat(COMPLETED.isLive()).isFalse();
    assertThat(CANCELLED.isLive()).isFalse();
    assertThat(NO_SHOW.isLive()).isFalse();
  }
}
