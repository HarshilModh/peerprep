package com.peerprep.matching;

/**
 * Invariant 6: append-only. WAITING is the only non-terminal status; a row leaves it exactly once
 * (to MATCHED, CANCELLED, or EXPIRED) and never returns. Requeue = a new row.
 */
public enum QueueStatus {
  WAITING,
  MATCHED,
  CANCELLED,
  EXPIRED
}
