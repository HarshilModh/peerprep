package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.auth.dto.AuthResponse;
import com.peerprep.auth.dto.LoginRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class AuthFlowIT extends BaseIntegrationTest {

  private String uniqueEmail() {
    return "user-" + UUID.randomUUID() + "@test.dev";
  }

  @Test
  void register_newEmail_returns201WithTokenAndRefreshCookie() {
    ResponseEntity<AuthResponse> response = registerUser(uniqueEmail());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody().accessToken()).isNotBlank();
    assertThat(response.getBody().user().id()).isNotBlank();
    assertThat(refreshCookie(response)).startsWith("pp_refresh=");
  }

  @Test
  void register_duplicateEmail_returns409() {
    String email = uniqueEmail();
    registerUser(email);

    ResponseEntity<String> response =
        rest.postForEntity(
            "/api/v1/auth/register",
            new com.peerprep.auth.dto.RegisterRequest(email, "password123", "Test User"),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void login_correctPassword_returnsAccessToken() {
    String email = uniqueEmail();
    registerUser(email);

    ResponseEntity<AuthResponse> response =
        rest.postForEntity(
            "/api/v1/auth/login", new LoginRequest(email, "password123"), AuthResponse.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody().accessToken()).isNotBlank();
  }

  @Test
  void login_wrongPassword_returns401() {
    String email = uniqueEmail();
    registerUser(email);

    ResponseEntity<String> response =
        rest.postForEntity(
            "/api/v1/auth/login", new LoginRequest(email, "wrong-password"), String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void me_withBearerToken_returnsProfile() {
    String email = uniqueEmail();
    String accessToken = registerUser(email).getBody().accessToken();

    ResponseEntity<String> response =
        rest.exchange(
            "/api/v1/users/me",
            HttpMethod.GET,
            new HttpEntity<>(bearer(accessToken)),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).contains(email);
  }

  @Test
  void me_withoutToken_returns401() {
    ResponseEntity<String> response = rest.getForEntity("/api/v1/users/me", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void refresh_validCookie_rotatesRefreshToken() {
    ResponseEntity<AuthResponse> registered = registerUser(uniqueEmail());
    String firstCookie = refreshCookie(registered);

    ResponseEntity<AuthResponse> refreshed = refresh(firstCookie, AuthResponse.class);

    assertThat(refreshed.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(refreshed.getBody().accessToken()).isNotBlank();
    assertThat(refreshCookie(refreshed)).isNotEqualTo(firstCookie);
  }

  @Test
  void refresh_reusedOldCookie_revokesAllTokensForUser() {
    ResponseEntity<AuthResponse> registered = registerUser(uniqueEmail());
    String firstCookie = refreshCookie(registered);
    String secondCookie = refreshCookie(refresh(firstCookie, AuthResponse.class));

    // Presenting the already-consumed first token is treated as theft...
    assertThat(refresh(firstCookie, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    // ...so even the legitimate successor token must now be dead.
    assertThat(refresh(secondCookie, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void logout_thenRefresh_returns401() {
    ResponseEntity<AuthResponse> registered = registerUser(uniqueEmail());
    String cookie = refreshCookie(registered);

    HttpHeaders headers = new HttpHeaders();
    headers.add(HttpHeaders.COOKIE, cookie);
    ResponseEntity<Void> logout =
        rest.exchange(
            "/api/v1/auth/logout", HttpMethod.POST, new HttpEntity<>(null, headers), Void.class);
    assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

    assertThat(refresh(cookie, String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private <T> ResponseEntity<T> refresh(String cookie, Class<T> responseType) {
    HttpHeaders headers = new HttpHeaders();
    headers.add(HttpHeaders.COOKIE, cookie);
    return rest.exchange(
        "/api/v1/auth/refresh", HttpMethod.POST, new HttpEntity<>(null, headers), responseType);
  }
}
