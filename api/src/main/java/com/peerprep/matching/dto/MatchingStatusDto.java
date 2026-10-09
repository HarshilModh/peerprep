package com.peerprep.matching.dto;

import com.peerprep.matching.SearchTier;
import java.time.Instant;

/**
 * The REST source of truth (invariant 5): whatever WebSocket events get lost, polling this endpoint
 * must always reveal the user's real matchmaking state.
 *
 * @param searchTier WAITING only: how far the search has widened so far
 * @param nextWideningAt WAITING only: when the search widens next (null once fully widened)
 */
public record MatchingStatusDto(
    MatchingState state,
    QueueEntryDto entry,
    String sessionId,
    SearchTier searchTier,
    Instant nextWideningAt) {

  public enum MatchingState {
    IDLE,
    WAITING,
    MATCHED,
    /** Last entry was removed by the server (owner went offline or waited too long). */
    EXPIRED
  }

  public static MatchingStatusDto idle() {
    return new MatchingStatusDto(MatchingState.IDLE, null, null, null, null);
  }

  public static MatchingStatusDto waiting(
      QueueEntryDto entry, SearchTier searchTier, Instant nextWideningAt) {
    return new MatchingStatusDto(MatchingState.WAITING, entry, null, searchTier, nextWideningAt);
  }

  public static MatchingStatusDto matched(QueueEntryDto entry, String sessionId) {
    return new MatchingStatusDto(MatchingState.MATCHED, entry, sessionId, null, null);
  }

  public static MatchingStatusDto expired(QueueEntryDto entry) {
    return new MatchingStatusDto(MatchingState.EXPIRED, entry, null, null, null);
  }
}
