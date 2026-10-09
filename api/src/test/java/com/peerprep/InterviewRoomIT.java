package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.interview.dto.PadDto;
import com.peerprep.interview.dto.QuestionDto;
import com.peerprep.interview.dto.UpdatePadRequest;
import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.session.dto.RoundDto;
import com.peerprep.session.dto.SessionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class InterviewRoomIT extends BaseIntegrationTest {

  @Test
  void activation_assignsQuestionsAndRoles_withRoleBasedReveal() {
    Room room = activeRoom(Topic.ALGORITHMS, Difficulty.MEDIUM);

    // Round 1: A (userA, the joiner who triggered the match) interviews B.
    SessionDto a = get(room.a(), room.sessionId());
    SessionDto b = get(room.b(), room.sessionId());
    assertThat(a.currentRound()).isEqualTo(1);
    assertThat(a.roundStartedAt()).isNotNull();
    assertThat(a.roundDurationSeconds()).isEqualTo(30 * 60);
    assertThat(a.yourRole()).isEqualTo(SessionDto.Role.INTERVIEWER);
    assertThat(b.yourRole()).isEqualTo(SessionDto.Role.CANDIDATE);

    // Interviewer sees the full script for round 1; their own round-2 question stays locked.
    QuestionDto aRound1 = round(a, 1).question();
    assertThat(aRound1.detailsVisible()).isTrue();
    assertThat(aRound1.hints()).isNotEmpty();
    assertThat(aRound1.rubric()).isNotEmpty();
    assertThat(aRound1.topic()).isEqualTo(Topic.ALGORITHMS);
    assertThat(aRound1.difficulty()).isEqualTo(Difficulty.MEDIUM);
    assertThat(round(a, 2).youAreCandidate()).isTrue();
    assertThat(round(a, 2).question()).isNull();

    // Candidate sees only the prompt of the live round, but may prep the round they'll run.
    QuestionDto bRound1 = round(b, 1).question();
    assertThat(bRound1.detailsVisible()).isFalse();
    assertThat(bRound1.prompt()).isNotBlank();
    assertThat(bRound1.hints()).isEmpty();
    assertThat(round(b, 2).question().detailsVisible()).isTrue();
    assertThat(round(b, 2).question().id()).isNotEqualTo(bRound1.id());
  }

  @Test
  void pad_onlyLiveCandidateWrites_andStaleVersionsConflict() {
    Room room = activeRoom(Topic.SQL, Difficulty.EASY);

    ResponseEntity<PadDto> first = putPad(room.b(), room.sessionId(), 1, "select 1;", 0);
    assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(first.getBody().version()).isEqualTo(1);

    // The interviewer watches but can't type.
    assertThat(putPad(room.a(), room.sessionId(), 1, "hijack", 1).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    // Same candidate, stale tab: based on version 0 again.
    assertThat(putPad(room.b(), room.sessionId(), 1, "other tab", 0).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);

    PadDto seenByInterviewer = getPad(room.a(), room.sessionId(), 1);
    assertThat(seenByInterviewer.content()).isEqualTo("select 1;");
    assertThat(seenByInterviewer.editable()).isFalse();
    assertThat(getPad(room.b(), room.sessionId(), 1).editable()).isTrue();
  }

  @Test
  void nextRound_swapsRoles_isIdempotent_andLocksPreviousPad() {
    Room room = activeRoom(Topic.BEHAVIORAL, Difficulty.HARD);

    SessionDto afterSwap = postRounds(room.b(), room.sessionId());
    assertThat(afterSwap.currentRound()).isEqualTo(2);
    assertThat(afterSwap.yourRole()).isEqualTo(SessionDto.Role.INTERVIEWER);
    // Round 1 is over, so B now sees its full script for review.
    assertThat(round(afterSwap, 1).question().detailsVisible()).isTrue();

    // Partner presses "swap" a moment later: no-op, still round 2.
    assertThat(postRounds(room.a(), room.sessionId()).currentRound()).isEqualTo(2);
    assertThat(get(room.a(), room.sessionId()).yourRole()).isEqualTo(SessionDto.Role.CANDIDATE);

    assertThat(putPad(room.b(), room.sessionId(), 1, "late edit", 0).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(putPad(room.a(), room.sessionId(), 2, "STAR notes", 0).getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void completedSession_revealsEverythingToBoth() {
    Room room = activeRoom(Topic.FRONTEND, Difficulty.EASY);
    action(room.a(), room.sessionId(), "complete");

    SessionDto a = get(room.a(), room.sessionId());
    assertThat(a.yourRole()).isNull();
    assertThat(a.rounds()).hasSize(2);
    assertThat(a.rounds()).allSatisfy(r -> assertThat(r.question().detailsVisible()).isTrue());
  }

  @Test
  void library_listsQuestionsForTopicWithDetails() {
    String token = newUser("lib").token();

    List<QuestionDto> sql =
        rest.exchange(
                "/api/v1/questions?topic=SQL",
                HttpMethod.GET,
                new HttpEntity<>(bearer(token)),
                new ParameterizedTypeReference<List<QuestionDto>>() {})
            .getBody();

    assertThat(sql).hasSize(6).allMatch(q -> q.topic() == Topic.SQL && q.detailsVisible());
    assertThat(sql.get(0).followUps()).isNotEmpty();
  }

  // --- helpers ---

  private record Room(String a, String b, String sessionId) {}

  private Room activeRoom(Topic topic, Difficulty difficulty) {
    JoinQueueRequest criteria = new JoinQueueRequest(topic, difficulty, ProgrammingLanguage.JAVA);
    String waiter = newUser("room").token();
    String joiner = newUser("room").token();
    rest.exchange(
        "/api/v1/queue-entries",
        HttpMethod.POST,
        new HttpEntity<>(criteria, bearer(waiter)),
        MatchingStatusDto.class);
    String sessionId =
        rest.exchange(
                "/api/v1/queue-entries",
                HttpMethod.POST,
                new HttpEntity<>(criteria, bearer(joiner)),
                MatchingStatusDto.class)
            .getBody()
            .sessionId();
    action(waiter, sessionId, "accept");
    action(joiner, sessionId, "accept");
    // The joiner ran the match, so it is the session's userA (round-1 interviewer).
    return new Room(joiner, waiter, sessionId);
  }

  private static RoundDto round(SessionDto session, int number) {
    return session.rounds().stream().filter(r -> r.number() == number).findFirst().orElseThrow();
  }

  private SessionDto get(String token, String sessionId) {
    return rest.exchange(
            "/api/v1/sessions/" + sessionId,
            HttpMethod.GET,
            new HttpEntity<>(bearer(token)),
            SessionDto.class)
        .getBody();
  }

  private SessionDto postRounds(String token, String sessionId) {
    ResponseEntity<SessionDto> response =
        rest.exchange(
            "/api/v1/sessions/" + sessionId + "/rounds",
            HttpMethod.POST,
            new HttpEntity<>(bearer(token)),
            SessionDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response.getBody();
  }

  private void action(String token, String sessionId, String action) {
    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/sessions/" + sessionId + "/" + action,
            HttpMethod.POST,
            new HttpEntity<>(bearer(token)),
            String.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
  }

  private PadDto getPad(String token, String sessionId, int round) {
    return rest.exchange(
            "/api/v1/sessions/" + sessionId + "/pads/" + round,
            HttpMethod.GET,
            new HttpEntity<>(bearer(token)),
            PadDto.class)
        .getBody();
  }

  private ResponseEntity<PadDto> putPad(
      String token, String sessionId, int round, String content, long baseVersion) {
    return rest.exchange(
        "/api/v1/sessions/" + sessionId + "/pads/" + round,
        HttpMethod.PUT,
        new HttpEntity<>(new UpdatePadRequest(content, baseVersion), bearer(token)),
        PadDto.class);
  }
}
