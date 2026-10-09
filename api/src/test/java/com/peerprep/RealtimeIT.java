package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.realtime.RealtimeEvent;
import com.peerprep.session.dto.SessionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import java.lang.reflect.Type;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

class RealtimeIT extends BaseIntegrationTest {

  @Autowired private StringRedisTemplate redis;

  @LocalServerPort private int port;

  @Test
  void matchFound_isDeliveredOverStompToTheWaitingUser() throws Exception {
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.ALGORITHMS, Difficulty.MEDIUM, ProgrammingLanguage.PYTHON);
    String tokenA = registerUser("ws-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    String tokenB = registerUser("ws-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();

    WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
    stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    StompHeaders connectHeaders = new StompHeaders();
    connectHeaders.add("Authorization", "Bearer " + tokenA);
    StompSession stompSession =
        stompClient
            .connectAsync(
                "ws://localhost:" + port + "/ws",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() {})
            .get(10, TimeUnit.SECONDS);

    CompletableFuture<RealtimeEvent> received = new CompletableFuture<>();
    stompSession.subscribe(
        "/user/queue/events",
        new StompFrameHandler() {
          @Override
          public Type getPayloadType(StompHeaders headers) {
            return RealtimeEvent.class;
          }

          @Override
          public void handleFrame(StompHeaders headers, Object payload) {
            received.complete((RealtimeEvent) payload);
          }
        });
    Thread.sleep(500); // give the broker a beat to register the subscription

    join(tokenA, criteria); // A waits...
    join(tokenB, criteria); // ...B arrives, matcher pairs them, commit fires the event

    RealtimeEvent event = received.get(10, TimeUnit.SECONDS);
    assertThat(event.type()).isEqualTo("MATCH_FOUND");
    assertThat(event.sessionId()).isNotBlank();
    stompSession.disconnect();
  }

  @Test
  void heartbeat_makesPartnerShowAsOnlineInSessionDto() {
    JoinQueueRequest criteria =
        new JoinQueueRequest(Topic.SYSTEM_DESIGN, Difficulty.MEDIUM, ProgrammingLanguage.GO);
    TestUser a = newUser("hb");
    String tokenB = registerUser("hb-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    join(a.token(), criteria);
    String sessionId = join(tokenB, criteria).sessionId();
    // Joining the queue counts as presence; simulate A closing the tab (TTL ran out).
    redis.delete("presence:" + a.id());

    ResponseEntity<SessionDto> before = getSession(tokenB, sessionId);
    assertThat(before.getBody().partnerOnline()).isFalse();

    assertThat(
            rest.exchange(
                    "/api/v1/presence/heartbeat",
                    HttpMethod.POST,
                    new HttpEntity<>(bearer(a.token())),
                    Void.class)
                .getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);

    ResponseEntity<SessionDto> after = getSession(tokenB, sessionId);
    assertThat(after.getBody().partnerOnline()).isTrue();
  }

  private ResponseEntity<SessionDto> getSession(String token, String sessionId) {
    return rest.exchange(
        "/api/v1/sessions/" + sessionId,
        HttpMethod.GET,
        new HttpEntity<>(bearer(token)),
        SessionDto.class);
  }

  private MatchingStatusDto join(String token, JoinQueueRequest criteria) {
    return rest.exchange(
            "/api/v1/queue-entries",
            HttpMethod.POST,
            new HttpEntity<>(criteria, bearer(token)),
            MatchingStatusDto.class)
        .getBody();
  }
}
