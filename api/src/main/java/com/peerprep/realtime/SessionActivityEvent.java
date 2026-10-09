package com.peerprep.realtime;

import java.util.List;
import java.util.UUID;

/**
 * In-session activity that isn't a status change (round swapped, pad edited). Delivered only after
 * commit, to the listed recipients. Invariant 5: best-effort — the client refetches GET
 * /sessions/{id} or GET /sessions/{id}/pads/{round} on receipt, and polls them anyway.
 */
public record SessionActivityEvent(UUID sessionId, List<UUID> recipients, String type) {}
