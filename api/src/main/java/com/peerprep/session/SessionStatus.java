package com.peerprep.session;

import java.util.Set;

/**
 * One-directional (invariant 3): PENDING_ACCEPT -> ACTIVE -> COMPLETED, or -> CANCELLED / NO_SHOW.
 * The matrix lives here so it is trivially unit-testable.
 */
public enum SessionStatus {
  PENDING_ACCEPT,
  ACTIVE,
  COMPLETED,
  CANCELLED,
  NO_SHOW;

  /** Live = still occupies both users: they may not join the queue or be matched again. */
  public boolean isLive() {
    return this == PENDING_ACCEPT || this == ACTIVE;
  }

  public boolean canTransitionTo(SessionStatus target) {
    return switch (this) {
      case PENDING_ACCEPT -> Set.of(ACTIVE, CANCELLED, NO_SHOW).contains(target);
      case ACTIVE -> Set.of(COMPLETED, CANCELLED).contains(target);
      case COMPLETED, CANCELLED, NO_SHOW -> false; // terminal
    };
  }
}
