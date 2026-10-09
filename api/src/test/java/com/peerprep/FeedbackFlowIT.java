package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.feedback.dto.FeedbackViewDto;
import com.peerprep.feedback.dto.SubmitFeedbackRequest;
import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.session.dto.SessionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import com.peerprep.user.dto.UserStatsDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class FeedbackFlowIT extends BaseIntegrationTest {

  @Test
  void feedbackExchange_revealsPartnerFeedbackAndQueuesSynthesis() {
    CompletedSession completed =
        completeSession(
            new JoinQueueRequest(Topic.FRONTEND, Difficulty.HARD, ProgrammingLanguage.CPP));

    // A submits; nothing is revealed yet.
    assertThat(
            submit(
                    completed.tokenA(),
                    completed.sessionId(),
                    new SubmitFeedbackRequest(5, "Great hints", "Talk through complexity"))
                .getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    FeedbackViewDto viewA = view(completed.tokenA(), completed.sessionId());
    assertThat(viewA.youSubmitted()).isTrue();
    assertThat(viewA.partnerSubmitted()).isFalse();
    assertThat(viewA.received()).isNull();

    // Duplicate submission is rejected.
    assertThat(
            submit(
                    completed.tokenA(),
                    completed.sessionId(),
                    new SubmitFeedbackRequest(4, "x", "y"))
                .getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    // B submits; both sides now see each other's feedback and synthesis is queued.
    submit(
        completed.tokenB(),
        completed.sessionId(),
        new SubmitFeedbackRequest(4, "Clear structure", "Practice edge cases"));
    FeedbackViewDto revealed = view(completed.tokenA(), completed.sessionId());
    assertThat(revealed.received()).isNotNull();
    assertThat(revealed.received().rating()).isEqualTo(4);
    assertThat(revealed.received().strengths()).isEqualTo("Clear structure");
    assertThat(revealed.synthesisStatus()).isNotNull(); // PENDING (or already FAILED in tests)

    // Stats and history reflect the completed session.
    UserStatsDto stats =
        rest.exchange(
                "/api/v1/users/me/stats",
                HttpMethod.GET,
                new HttpEntity<>(bearer(completed.tokenA())),
                UserStatsDto.class)
            .getBody();
    assertThat(stats.completedSessions()).isEqualTo(1);
    assertThat(stats.averageRatingReceived()).isEqualTo(4.0);
    assertThat(stats.feedbackGiven()).isEqualTo(1);

    List<SessionDto> history =
        rest.exchange(
                "/api/v1/sessions",
                HttpMethod.GET,
                new HttpEntity<>(bearer(completed.tokenA())),
                new ParameterizedTypeReference<List<SessionDto>>() {})
            .getBody();
    assertThat(history).hasSize(1);
    assertThat(history.get(0).id()).isEqualTo(completed.sessionId());
  }

  @Test
  void submit_onSessionNotCompleted_returns409() {
    // Matched but never accepted: still PENDING_ACCEPT.
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.HARD, ProgrammingLanguage.TYPESCRIPT);
    String tokenA = register();
    String tokenB = register();
    join(tokenA, criteria);
    String sessionId = join(tokenB, criteria).sessionId();

    assertThat(
            submit(tokenA, sessionId, new SubmitFeedbackRequest(3, "n/a", "n/a")).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void submit_ratingOutOfRange_returns400() {
    CompletedSession completed =
        completeSession(
            new JoinQueueRequest(
                Topic.BEHAVIORAL, Difficulty.HARD, ProgrammingLanguage.JAVASCRIPT));

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/sessions/" + completed.sessionId() + "/feedback",
            HttpMethod.POST,
            new HttpEntity<>(
                "{\"rating\":6,\"strengths\":\"x\",\"improvements\":\"y\"}",
                bearer(completed.tokenA())),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  // --- helpers ---

  private CompletedSession completeSession(JoinQueueRequest criteria) {
    String tokenA = register();
    String tokenB = register();
    join(tokenA, criteria);
    String sessionId = join(tokenB, criteria).sessionId();
    sessionAction(tokenA, sessionId, "accept");
    sessionAction(tokenB, sessionId, "accept");
    sessionAction(tokenA, sessionId, "complete");
    return new CompletedSession(tokenA, tokenB, sessionId);
  }

  private String register() {
    return registerUser("fb-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
  }

  private MatchingStatusDto join(String token, JoinQueueRequest criteria) {
    return rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(token)),
            MatchingStatusDto.class)
        .getBody();
  }

  private void sessionAction(String token, String sessionId, String action) {
    rest.exchange(
        "/api/v1/sessions/" + sessionId + "/" + action,
        HttpMethod.POST,
        new HttpEntity<>(bearer(token)),
        SessionDto.class);
  }

  private ResponseEntity<Void> submit(
      String token, String sessionId, SubmitFeedbackRequest request) {
    return rest.exchange(
        "/api/v1/sessions/" + sessionId + "/feedback",
        HttpMethod.POST,
        new HttpEntity<>(request, bearer(token)),
        Void.class);
  }

  private FeedbackViewDto view(String token, String sessionId) {
    return rest.exchange(
            "/api/v1/sessions/" + sessionId + "/feedback",
            HttpMethod.GET,
            new HttpEntity<>(bearer(token)),
            FeedbackViewDto.class)
        .getBody();
  }

  private record CompletedSession(String tokenA, String tokenB, String sessionId) {}
}
