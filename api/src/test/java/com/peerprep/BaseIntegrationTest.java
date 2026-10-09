package com.peerprep;

import com.peerprep.auth.dto.AuthResponse;
import com.peerprep.auth.dto.RegisterRequest;
import com.peerprep.user.dto.UserDto;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Shared base for integration tests: one Spring context (and therefore one Postgres container) is
 * reused across all subclasses via Spring's context cache — never use @DirtiesContext.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

  @Autowired protected TestRestTemplate rest;

  @Autowired private JdbcTemplate jdbcTemplate;

  /**
   * The context (and database) is shared by every test class, and the matcher pairs across
   * difficulty/language within a topic — so a WAITING entry left behind by one test could be paired
   * by the next. Every test starts from an empty queue instead.
   */
  @BeforeEach
  void emptyTheQueue() {
    jdbcTemplate.update("update queue_entries set status = 'EXPIRED' where status = 'WAITING'");
  }

  protected record TestUser(String token, UUID id) {}

  protected TestUser newUser(String prefix) {
    String token =
        registerUser(prefix + "-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
    UserDto me =
        rest.exchange(
                "/api/v1/users/me", HttpMethod.GET, new HttpEntity<>(bearer(token)), UserDto.class)
            .getBody();
    return new TestUser(token, UUID.fromString(me.id()));
  }

  protected ResponseEntity<AuthResponse> registerUser(String email) {
    return rest.postForEntity(
        "/api/v1/auth/register",
        new RegisterRequest(email, "password123", "Test User"),
        AuthResponse.class);
  }

  protected HttpHeaders bearer(String accessToken) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(accessToken);
    headers.setContentType(MediaType.APPLICATION_JSON);
    return headers;
  }

  /** Extracts the "pp_refresh=..." pair from Set-Cookie, ready to send back as a Cookie header. */
  protected String refreshCookie(ResponseEntity<?> response) {
    return response.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE).stream()
        .filter(cookie -> cookie.startsWith("pp_refresh="))
        .map(cookie -> cookie.split(";")[0])
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("No pp_refresh cookie in response"));
  }
}
