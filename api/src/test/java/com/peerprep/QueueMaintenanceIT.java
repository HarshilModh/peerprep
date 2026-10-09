package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.matching.MatchingService;
import com.peerprep.matching.QueueEntry;
import com.peerprep.matching.QueueEntryRepository;
import com.peerprep.matching.QueueStatus;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;

/**
 * The queue sweep: abandoned-entry expiry and search widening. The test profile puts every
 * threshold hours away and parks the scheduled sweep, so these tests seed past timestamps and call
 * the same MatchingService methods the job calls.
 */
class QueueMaintenanceIT extends BaseIntegrationTest {

  @Autowired private QueueEntryRepository queueEntryRepository;
  @Autowired private MatchingService matchingService;

  @Test
  void expireAbandonedEntries_ownerOffline_expiresAndStatusSaysSo() {
    TestUser ghost = newUser("ghost"); // registered, never heartbeated
    UUID entryId = seed(ghost.id(), Difficulty.EASY, Instant.now().minus(Duration.ofHours(2)));

    matchingService.expireAbandonedEntries();

    assertThat(queueEntryRepository.findById(entryId).orElseThrow().getStatus())
        .isEqualTo(QueueStatus.EXPIRED);
    assertThat(status(ghost.token()).state()).isEqualTo(MatchingStatusDto.MatchingState.EXPIRED);
  }

  @Test
  void expireAbandonedEntries_ownerHeartbeating_keepsWaiting() {
    TestUser present = newUser("present");
    rest.exchange(
        "/api/v1/presence/heartbeat",
        HttpMethod.POST,
        new HttpEntity<>(bearer(present.token())),
        Void.class);
    UUID entryId = seed(present.id(), Difficulty.EASY, Instant.now().minus(Duration.ofHours(2)));

    matchingService.expireAbandonedEntries();

    assertThat(queueEntryRepository.findById(entryId).orElseThrow().getStatus())
        .isEqualTo(QueueStatus.WAITING);
  }

  @Test
  void retryMatch_twoWidenedWaitersWithDifferentDifficulties_pairsThem() {
    // Both have waited past the BROAD threshold (2h in the test profile): EASY meets HARD.
    Instant longAgo = Instant.now().minus(Duration.ofHours(3));
    TestUser a = newUser("wide");
    TestUser b = newUser("wide");
    UUID entryA = seed(a.id(), Difficulty.EASY, longAgo, Instant.now());
    UUID entryB = seed(b.id(), Difficulty.HARD, longAgo, Instant.now());

    matchingService.retryMatch(entryA);

    QueueEntry matchedA = queueEntryRepository.findById(entryA).orElseThrow();
    QueueEntry matchedB = queueEntryRepository.findById(entryB).orElseThrow();
    assertThat(matchedA.getStatus()).isEqualTo(QueueStatus.MATCHED);
    assertThat(matchedB.getStatus()).isEqualTo(QueueStatus.MATCHED);
    assertThat(matchedA.getMatchedSessionId()).isEqualTo(matchedB.getMatchedSessionId());
  }

  @Test
  void retryMatch_entryNoLongerWaiting_isANoOp() {
    TestUser a = newUser("gone");
    UUID entryId = seed(a.id(), Difficulty.MEDIUM, Instant.now().minus(Duration.ofHours(3)));
    rest.exchange(
        "/api/v1/queue-entries/current",
        HttpMethod.DELETE,
        new HttpEntity<>(bearer(a.token())),
        Void.class);

    matchingService.retryMatch(entryId);

    assertThat(queueEntryRepository.findById(entryId).orElseThrow().getStatus())
        .isEqualTo(QueueStatus.CANCELLED);
  }

  private UUID seed(UUID userId, Difficulty difficulty, Instant joinedAndCreatedAt) {
    return seed(userId, difficulty, joinedAndCreatedAt, joinedAndCreatedAt);
  }

  private UUID seed(UUID userId, Difficulty difficulty, Instant joinedAt, Instant createdAt) {
    return queueEntryRepository
        .save(
            new QueueEntry(
                UuidCreator.getTimeOrderedEpoch(),
                userId,
                Topic.ALGORITHMS,
                difficulty,
                ProgrammingLanguage.PYTHON,
                joinedAt,
                createdAt))
        .getId();
  }

  private MatchingStatusDto status(String token) {
    return rest.exchange(
            "/api/v1/matching/status",
            HttpMethod.GET,
            new HttpEntity<>(bearer(token)),
            MatchingStatusDto.class)
        .getBody();
  }
}
