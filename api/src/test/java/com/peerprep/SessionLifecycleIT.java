package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.session.SessionStatus;
import com.peerprep.session.dto.SessionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class SessionLifecycleIT extends BaseIntegrationTest {

  /** Register two users, queue both with the given (unique-per-test) criteria, return the pair. */
  private MatchedPair matchedPair(JoinQueueRequest criteria) {
    String tokenA = registerUser("life-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    String tokenB = registerUser("life-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    join(tokenA, criteria);
    ResponseEntity<MatchingStatusDto> second =
        rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(tokenB)),
            MatchingStatusDto.class);
    assertThat(second.getBody().state()).isEqualTo(MatchingStatusDto.MatchingState.MATCHED);
    return new MatchedPair(tokenA, tokenB, second.getBody().sessionId());
  }

  @Test
  void accept_byBothUsers_activatesSession() {
    MatchedPair pair =
        matchedPair(
            new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.HARD, ProgrammingLanguage.GO));

    SessionDto afterFirst = post(pair.tokenA(), "/accept", pair.sessionId());
    assertThat(afterFirst.status()).isEqualTo(SessionStatus.PENDING_ACCEPT);
    assertThat(afterFirst.youAccepted()).isTrue();
    assertThat(afterFirst.partnerAccepted()).isFalse();

    SessionDto afterSecond = post(pair.tokenB(), "/accept", pair.sessionId());
    assertThat(afterSecond.status()).isEqualTo(SessionStatus.ACTIVE);
    assertThat(afterSecond.startedAt()).isNotNull();
  }

  @Test
  void decline_cancelsSessionAndRequeuesPartner() {
    MatchedPair pair =
        matchedPair(
            new JoinQueueRequest(Topic.SYSTEM_DESIGN, Difficulty.EASY, ProgrammingLanguage.JAVA));

    SessionDto declined = post(pair.tokenA(), "/decline", pair.sessionId());
    assertThat(declined.status()).isEqualTo(SessionStatus.CANCELLED);

    // Invariant 6: the non-offending partner is back in line...
    MatchingStatusDto partnerStatus = matchingStatus(pair.tokenB());
    assertThat(partnerStatus.state()).isEqualTo(MatchingStatusDto.MatchingState.WAITING);
    // ...and the decliner is not.
    assertThat(matchingStatus(pair.tokenA()).state())
        .isNotEqualTo(MatchingStatusDto.MatchingState.WAITING);
  }

  @Test
  void complete_activeSession_completesWithEndedAt() {
    MatchedPair pair =
        matchedPair(
            new JoinQueueRequest(Topic.BEHAVIORAL, Difficulty.MEDIUM, ProgrammingLanguage.PYTHON));
    post(pair.tokenA(), "/accept", pair.sessionId());
    post(pair.tokenB(), "/accept", pair.sessionId());

    SessionDto completed = post(pair.tokenA(), "/complete", pair.sessionId());

    assertThat(completed.status()).isEqualTo(SessionStatus.COMPLETED);
    assertThat(completed.endedAt()).isNotNull();
  }

  @Test
  void complete_pendingSession_returns409IllegalTransition() {
    MatchedPair pair =
        matchedPair(
            new JoinQueueRequest(Topic.SQL, Difficulty.HARD, ProgrammingLanguage.TYPESCRIPT));

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/sessions/" + pair.sessionId() + "/complete",
            HttpMethod.POST,
            new HttpEntity<>(bearer(pair.tokenA())),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void get_byNonParticipant_returns404() {
    MatchedPair pair =
        matchedPair(
            new JoinQueueRequest(
                Topic.FRONTEND, Difficulty.MEDIUM, ProgrammingLanguage.JAVASCRIPT));
    String stranger =
        registerUser("stranger-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/sessions/" + pair.sessionId(),
            HttpMethod.GET,
            new HttpEntity<>(bearer(stranger)),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  private SessionDto post(String token, String action, String sessionId) {
    ResponseEntity<SessionDto> response =
        rest.exchange(
            "/api/v1/sessions/" + sessionId + action,
            HttpMethod.POST,
            new HttpEntity<>(bearer(token)),
            SessionDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private void join(String token, JoinQueueRequest criteria) {
    rest.exchange(
        "/api/v1/queue-entries",
        HttpMethod.POST,
        new HttpEntity<>(criteria, bearer(token)),
        MatchingStatusDto.class);
  }

  private MatchingStatusDto matchingStatus(String token) {
    return rest.exchange(
            "/api/v1/matching/status",
            HttpMethod.GET,
            new HttpEntity<>(bearer(token)),
            MatchingStatusDto.class)
        .getBody();
  }

  private record MatchedPair(String tokenA, String tokenB, String sessionId) {}
}
