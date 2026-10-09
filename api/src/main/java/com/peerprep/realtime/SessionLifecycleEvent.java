package com.peerprep.realtime;

import com.peerprep.session.SessionStatus;
import java.util.UUID;

/** Published by SessionService.transition(...); delivered only after commit. */
public record SessionLifecycleEvent(
    UUID sessionId, UUID userA, UUID userB, SessionStatus newStatus) {}
