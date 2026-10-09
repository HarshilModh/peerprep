package com.peerprep.matching;

/**
 * How far a waiting entry's criteria have been relaxed. Grows with time in queue (measured from
 * joinedAt, so a requeued user keeps the reach they had already earned). A pair is compatible when
 * their difficulty distance fits within the larger reach of the two.
 */
public enum SearchTier {
  /** Same difficulty (and same language for coding topics). */
  EXACT(0),
  /** Difficulty may differ by one step (EASY-MEDIUM, MEDIUM-HARD). */
  ADJACENT(1),
  /** Any difficulty, and language no longer required for coding topics. */
  BROAD(2);

  private final int difficultyReach;

  SearchTier(int difficultyReach) {
    this.difficultyReach = difficultyReach;
  }

  public int difficultyReach() {
    return difficultyReach;
  }
}
