package com.peerprep.realtime;

import java.util.UUID;

/** Published by the pairing engine inside its transaction; delivered only after commit. */
public record MatchFoundEvent(UUID userA, UUID userB, UUID sessionId) {}
