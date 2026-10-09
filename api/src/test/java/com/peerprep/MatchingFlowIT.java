package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.matching.QueueEntry;
import com.peerprep.matching.QueueEntryRepository;
import com.peerprep.matching.SearchTier;
import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.matching.dto.QueueStatsDto;
import com.peerprep.session.Session;
import com.peerprep.session.SessionRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class MatchingFlowIT extends BaseIntegrationTest {

  @Autowired private QueueEntryRepository queueEntryRepository;
  @Autowired private SessionRepository sessionRepository;

  // BaseIntegrationTest empties the queue before each test, so tests can't pair with each
  // other's leftover WAITING entries.
  private String registerAndGetToken() {
    return registerUser("queue-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
  }

  @Test
  void join_withExplicitCriteria_returns201Waiting() {
    String token = registerAndGetToken();
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.SYSTEM_DESIGN, Difficulty.HARD, ProgrammingLanguage.PYTHON);

    ResponseEntity<MatchingStatusDto> response =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(token)),
            MatchingStatusDto.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody().state()).isEqualTo(MatchingStatusDto.MatchingState.WAITING);
    assertThat(response.getBody().entry().topic()).isEqualTo(Topic.SYSTEM_DESIGN);
  }

  @Test
  void join_secondCompatibleUser_returns201Matched() {
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.BEHAVIORAL, Difficulty.EASY, ProgrammingLanguage.OTHER);
    join(registerAndGetToken(), criteria);

    ResponseEntity<MatchingStatusDto> second =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(registerAndGetToken())),
            MatchingStatusDto.class);

    assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(second.getBody().state()).isEqualTo(MatchingStatusDto.MatchingState.MATCHED);
    assertThat(second.getBody().sessionId()).isNotBlank();
  }

  @Test
  void join_whileAlreadyWaiting_returns409() {
    String token = registerAndGetToken();
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.FRONTEND, Difficulty.EASY, ProgrammingLanguage.GO);
    join(token, criteria);

    ResponseEntity<String> second =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(token)),
            String.class);

    assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void join_noBodyAndNoSavedPreferences_returns400() {
    String token = registerAndGetToken();

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(null, bearer(token)),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void leave_whileWaiting_cancelsAndStatusGoesIdle() {
    String token = registerAndGetToken();
    join(token, new JoinQueueRequest(Topic.SQL, Difficulty.MEDIUM, ProgrammingLanguage.CPP));

    ResponseEntity<Void> leave =
        rest.exchange(
            "/api/v1/queue-entries/current",
            HttpMethod.DELETE,
            new HttpEntity<>(bearer(token)),
            Void.class);
    assertThat(leave.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

    assertThat(status(token).state()).isEqualTo(MatchingStatusDto.MatchingState.IDLE);
  }

  @Test
  void leave_withoutWaitingEntry_returns404() {
    String token = registerAndGetToken();

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/queue-entries/current",
            HttpMethod.DELETE,
            new HttpEntity<>(bearer(token)),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void status_neverJoined_returnsIdle() {
    String token = registerAndGetToken();

    assertThat(status(token).state()).isEqualTo(MatchingStatusDto.MatchingState.IDLE);
  }

  @Test
  void join_whileInLiveSession_returns409() {
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.EASY, ProgrammingLanguage.PYTHON);
    String tokenA = registerAndGetToken();
    join(tokenA, criteria);
    join(registerAndGetToken(), criteria); // matched → both now in a PENDING_ACCEPT session

    ResponseEntity<String> again =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(tokenA)),
            String.class);

    assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(status(tokenA).state()).isEqualTo(MatchingStatusDto.MatchingState.MATCHED);
  }

  @Test
  void status_afterSessionEnds_returnsIdleNotStaleMatch() {
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.FRONTEND, Difficulty.HARD, ProgrammingLanguage.TYPESCRIPT);
    String tokenA = registerAndGetToken();
    join(tokenA, criteria);
    String tokenB = registerAndGetToken();
    String sessionId = joinAndGet(tokenB, criteria).sessionId();

    rest.exchange(
        "/api/v1/sessions/" + sessionId + "/decline",
        HttpMethod.POST,
        new HttpEntity<>(bearer(tokenB)),
        String.class);

    // B's latest entry is still MATCHED, but its session is dead: B is simply idle again.
    assertThat(status(tokenB).state()).isEqualTo(MatchingStatusDto.MatchingState.IDLE);
    assertThat(status(tokenB).sessionId()).isNull();
  }

  @Test
  void join_codingTopicDifferentLanguages_bothKeepWaiting() {
    join(
        registerAndGetToken(),
        new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.MEDIUM, ProgrammingLanguage.JAVA));

    MatchingStatusDto second =
        joinAndGet(
            registerAndGetToken(),
            new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.MEDIUM, ProgrammingLanguage.GO));

    assertThat(second.state()).isEqualTo(MatchingStatusDto.MatchingState.WAITING);
    assertThat(second.searchTier()).isEqualTo(SearchTier.EXACT);
    assertThat(second.nextWideningAt()).isNotNull();
  }

  @Test
  void join_languageAgnosticTopicDifferentLanguages_matches() {
    join(
        registerAndGetToken(),
        new JoinQueueRequest(Topic.SYSTEM_DESIGN, Difficulty.EASY, ProgrammingLanguage.JAVA));

    MatchingStatusDto second =
        joinAndGet(
            registerAndGetToken(),
            new JoinQueueRequest(Topic.SYSTEM_DESIGN, Difficulty.EASY, ProgrammingLanguage.GO));

    assertThat(second.state()).isEqualTo(MatchingStatusDto.MatchingState.MATCHED);
  }

  @Test
  void join_adjacentDifficultyFreshWaiter_staysWaiting() {
    seedWaiting(newUser("queue").id(), Difficulty.MEDIUM, Instant.now()); // EXACT reach

    MatchingStatusDto joined =
        joinAndGet(
            registerAndGetToken(),
            new JoinQueueRequest(Topic.SQL, Difficulty.HARD, ProgrammingLanguage.JAVA));

    assertThat(joined.state()).isEqualTo(MatchingStatusDto.MatchingState.WAITING);
  }

  @Test
  void join_adjacentDifficultyWidenedWaiter_matches() {
    // Test profile widens to ADJACENT after 1h; this waiter has been in line for 90 minutes.
    TestUser patient = newUser("queue");
    seedWaiting(patient.id(), Difficulty.EASY, Instant.now().minus(Duration.ofMinutes(90)));

    MatchingStatusDto joined =
        joinAndGet(
            registerAndGetToken(),
            new JoinQueueRequest(Topic.SQL, Difficulty.MEDIUM, ProgrammingLanguage.JAVA));

    assertThat(joined.state()).isEqualTo(MatchingStatusDto.MatchingState.MATCHED);
    Session session = sessionRepository.findById(UUID.fromString(joined.sessionId())).orElseThrow();
    assertThat(session.isParticipant(patient.id())).isTrue();
    assertThat(session.getDifficulty()).isEqualTo(Difficulty.EASY); // the easier of the two
  }

  @Test
  void join_prefersExactDifficultyOverOlderAdjacentWaiter() {
    TestUser adjacent = newUser("queue");
    seedWaiting(adjacent.id(), Difficulty.EASY, Instant.now().minus(Duration.ofMinutes(90)));
    TestUser exact = newUser("queue");
    seedWaiting(exact.id(), Difficulty.MEDIUM, Instant.now());

    MatchingStatusDto joined =
        joinAndGet(
            registerAndGetToken(),
            new JoinQueueRequest(Topic.SQL, Difficulty.MEDIUM, ProgrammingLanguage.JAVA));

    Session session = sessionRepository.findById(UUID.fromString(joined.sessionId())).orElseThrow();
    assertThat(session.isParticipant(exact.id())).isTrue();
  }

  @Test
  void queueStats_countsWaitingEntriesPerTopic() {
    String token = registerAndGetToken();
    join(token, new JoinQueueRequest(Topic.BEHAVIORAL, Difficulty.HARD, ProgrammingLanguage.JAVA));

    QueueStatsDto stats =
        rest.exchange(
                "/api/v1/queue-stats",
                HttpMethod.GET,
                new HttpEntity<>(bearer(token)),
                QueueStatsDto.class)
            .getBody();

    assertThat(stats.topics()).hasSize(Topic.values().length);
    assertThat(stats.topics())
        .filteredOn(t -> t.topic() == Topic.BEHAVIORAL)
        .singleElement()
        .satisfies(t -> assertThat(t.waiting()).isEqualTo(1));
  }

  private void seedWaiting(UUID userId, Difficulty difficulty, Instant joinedAt) {
    queueEntryRepository.save(
        new QueueEntry(
            UuidCreator.getTimeOrderedEpoch(),
            userId,
            Topic.SQL,
            difficulty,
            ProgrammingLanguage.JAVA,
            joinedAt,
            Instant.now()));
  }

  private MatchingStatusDto joinAndGet(String token, JoinQueueRequest criteria) {
    return rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(token)),
            MatchingStatusDto.class)
        .getBody();
  }

  private void join(String token, JoinQueueRequest criteria) {
    rest.exchange(
        "/api/v1/queue-entries",
        HttpMethod.POST,
        new HttpEntity<>(criteria, bearer(token)),
        MatchingStatusDto.class);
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
