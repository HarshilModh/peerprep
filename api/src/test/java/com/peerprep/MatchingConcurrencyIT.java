package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.matching.MatchingService;
import com.peerprep.matching.QueueEntry;
import com.peerprep.matching.QueueEntryRepository;
import com.peerprep.matching.QueueStatus;
import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * THE tests for invariant 1 (exactly-once pairing). The CLAUDE.md-mandated pattern: fire N
 * concurrent joins and assert at the database level that no entry is double-matched and no user
 * lands in two sessions — for the plain bucket, for cross-language pairing, and for joins racing
 * the relaxation sweep.
 */
class MatchingConcurrencyIT extends BaseIntegrationTest {

  private static final int USERS = 20; // even → every entry should end up MATCHED

  @Autowired private QueueEntryRepository queueEntryRepository;
  @Autowired private SessionRepository sessionRepository;
  @Autowired private MatchingService matchingService;

  @Test
  void concurrentJoins_identicalCriteria_pairEveryoneExactlyOnce() throws Exception {
    List<TestUser> users = newUsers(USERS);

    fireConcurrently(
        users,
        i -> new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.MEDIUM, ProgrammingLanguage.JAVA),
        List.of());

    Set<UUID> userIds = idsOf(users);
    assertExactlyOncePairing(userIds);
    // Liveness: with an even number of identical-criteria users, everyone pairs.
    assertThat(entriesOf(userIds)).allMatch(entry -> entry.getStatus() == QueueStatus.MATCHED);
    assertThat(sessionsOf(userIds)).hasSize(USERS / 2);
  }

  @Test
  void concurrentJoins_languageAgnosticTopicMixedLanguages_pairEveryoneExactlyOnce()
      throws Exception {
    List<TestUser> users = newUsers(USERS);
    ProgrammingLanguage[] languages = ProgrammingLanguage.values();

    // Different language per user: only the per-TOPIC advisory lock makes these joins see each
    // other. With the old per-(topic, difficulty, language) lock they would scan concurrently,
    // miss each other's uncommitted rows, and strand users in WAITING.
    fireConcurrently(
        users,
        i ->
            new JoinQueueRequest(
                Topic.BEHAVIORAL, Difficulty.MEDIUM, languages[i % languages.length]),
        List.of());

    Set<UUID> userIds = idsOf(users);
    assertExactlyOncePairing(userIds);
    assertThat(entriesOf(userIds)).allMatch(entry -> entry.getStatus() == QueueStatus.MATCHED);
    assertThat(sessionsOf(userIds)).hasSize(USERS / 2);
  }

  @Test
  void concurrentJoinsRacingSweep_relaxedWaiters_neverDoubleMatchAndLeaveNoCompatiblePair()
      throws Exception {
    // Old waiters (BROAD reach under the test profile's 2h threshold) with mixed difficulties...
    List<TestUser> waiters = newUsers(8);
    Instant longAgo = Instant.now().minus(Duration.ofHours(3));
    List<UUID> waiterEntries = new ArrayList<>();
    Difficulty[] difficulties = Difficulty.values();
    for (int i = 0; i < waiters.size(); i++) {
      waiterEntries.add(
          seedWaiting(waiters.get(i).id(), difficulties[i % difficulties.length], longAgo));
    }
    // ...then fresh joiners (EXACT reach) with mixed difficulties, while the relaxation sweep
    // retries every old waiter at the same moment.
    List<TestUser> joiners = newUsers(12);
    List<Callable<Object>> sweepRetries =
        waiterEntries.stream()
            .map(
                entryId ->
                    (Callable<Object>)
                        () -> {
                          matchingService.retryMatch(entryId);
                          return null;
                        })
            .toList();

    fireConcurrently(
        joiners,
        i ->
            new JoinQueueRequest(
                Topic.ALGORITHMS, difficulties[i % difficulties.length], ProgrammingLanguage.GO),
        sweepRetries);

    Set<UUID> userIds = idsOf(Stream.concat(waiters.stream(), joiners.stream()).toList());
    assertExactlyOncePairing(userIds);

    // Liveness: no two entries that COULD pair are both still waiting.
    Instant now = Instant.now();
    List<QueueEntry> stillWaiting =
        entriesOf(userIds).stream().filter(e -> e.getStatus() == QueueStatus.WAITING).toList();
    for (QueueEntry a : stillWaiting) {
      for (QueueEntry b : stillWaiting) {
        if (a != b) {
          assertThat(compatible(a, b, now))
              .as("compatible entries %s and %s were both left WAITING", a.getId(), b.getId())
              .isFalse();
        }
      }
    }
  }

  // --- helpers ---

  /** Every join (and extra task) blocks on one latch, then all hit the matcher at once. */
  private void fireConcurrently(
      List<TestUser> users, IntFunction<JoinQueueRequest> criteria, List<Callable<Object>> extra)
      throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(users.size() + extra.size());
    CountDownLatch startGun = new CountDownLatch(1);
    List<Future<ResponseEntity<String>>> joins =
        IntStream.range(0, users.size())
            .mapToObj(
                i ->
                    pool.submit(
                        () -> {
                          startGun.await();
                          return rest.exchange(
                              "/api/v1/queue-entries",
                              HttpMethod.POST,
                              new HttpEntity<>(criteria.apply(i), bearer(users.get(i).token())),
                              String.class);
                        }))
            .toList();
    List<Future<Object>> others =
        extra.stream()
            .map(
                task ->
                    pool.submit(
                        () -> {
                          startGun.await();
                          return task.call();
                        }))
            .toList();
    startGun.countDown();
    for (Future<ResponseEntity<String>> join : joins) {
      assertThat(join.get().getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }
    for (Future<Object> other : others) {
      other.get(); // rethrows anything the sweep threw
    }
    pool.shutdown();
  }

  /** Safety (invariant 1): never violated, no matter how slow or contended. */
  private void assertExactlyOncePairing(Set<UUID> userIds) {
    List<Session> created = sessionsOf(userIds);
    for (Session session : created) {
      assertThat(session.getUserA()).isNotEqualTo(session.getUserB()); // invariant 2
    }
    List<UUID> usersInSessions =
        created.stream().flatMap(s -> Stream.of(s.getUserA(), s.getUserB())).toList();
    assertThat(usersInSessions)
        .as("a user must never appear in two sessions")
        .doesNotHaveDuplicates();
    Map<UUID, Long> entriesPerSession =
        entriesOf(userIds).stream()
            .filter(e -> e.getStatus() == QueueStatus.MATCHED)
            .map(QueueEntry::getMatchedSessionId)
            .collect(Collectors.groupingBy(id -> id, Collectors.counting()));
    assertThat(entriesPerSession).hasSize(created.size());
    assertThat(entriesPerSession.values())
        .as("every session must be referenced by exactly its two member entries")
        .allMatch(count -> count == 2);
  }

  /** Mirrors the matcher's rule under the test profile (ADJACENT at 1h, BROAD at 2h). */
  private static boolean compatible(QueueEntry a, QueueEntry b, Instant now) {
    int reach = Math.max(reach(a, now), reach(b, now));
    int distance = Math.abs(a.getDifficulty().ordinal() - b.getDifficulty().ordinal());
    boolean languageOk =
        a.getTopic().isLanguageAgnostic() || a.getLanguage() == b.getLanguage() || reach >= 2;
    return a.getTopic() == b.getTopic() && distance <= reach && languageOk;
  }

  private static int reach(QueueEntry entry, Instant now) {
    Duration waited = Duration.between(entry.getJoinedAt(), now);
    if (waited.compareTo(Duration.ofHours(2)) >= 0) {
      return 2;
    }
    return waited.compareTo(Duration.ofHours(1)) >= 0 ? 1 : 0;
  }

  private UUID seedWaiting(UUID userId, Difficulty difficulty, Instant joinedAt) {
    // createdAt = now: a requeued entry keeps an old joinedAt but is itself brand new, so the
    // abandoned-entry sweep leaves it alone.
    return queueEntryRepository
        .save(
            new QueueEntry(
                UuidCreator.getTimeOrderedEpoch(),
                userId,
                Topic.ALGORITHMS,
                difficulty,
                ProgrammingLanguage.JAVA,
                joinedAt,
                Instant.now()))
        .getId();
  }

  private List<TestUser> newUsers(int count) {
    return IntStream.range(0, count).mapToObj(i -> newUser("conc")).toList();
  }

  private static Set<UUID> idsOf(List<TestUser> users) {
    return users.stream().map(TestUser::id).collect(Collectors.toUnmodifiableSet());
  }

  private List<QueueEntry> entriesOf(Set<UUID> userIds) {
    return queueEntryRepository.findAll().stream()
        .filter(entry -> userIds.contains(entry.getUserId()))
        .toList();
  }

  private List<Session> sessionsOf(Set<UUID> userIds) {
    return sessionRepository.findAll().stream()
        .filter(s -> userIds.contains(s.getUserA()) || userIds.contains(s.getUserB()))
        .toList();
  }
}
