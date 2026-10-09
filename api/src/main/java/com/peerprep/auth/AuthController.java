package com.peerprep.auth;

import com.peerprep.auth.dto.AuthResponse;
import com.peerprep.auth.dto.AuthResult;
import com.peerprep.auth.dto.LoginRequest;
import com.peerprep.auth.dto.RegisterRequest;
import com.peerprep.common.exception.InvalidRefreshTokenException;
import jakarta.validation.Valid;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

  static final String REFRESH_COOKIE = "pp_refresh";

  private final AuthService authService;
  private final AuthProperties authProperties;

  @PostMapping("/register")
  public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
    return respondWithTokens(authService.register(request), HttpStatus.CREATED);
  }

  @PostMapping("/login")
  public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
    return respondWithTokens(authService.login(request), HttpStatus.OK);
  }

  @PostMapping("/refresh")
  public ResponseEntity<AuthResponse> refresh(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    if (refreshToken == null) {
      throw new InvalidRefreshTokenException();
    }
    return respondWithTokens(authService.refresh(refreshToken), HttpStatus.OK);
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    if (refreshToken != null) {
      authService.logout(refreshToken);
    }
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, clearedRefreshCookie().toString())
        .build();
  }

  private ResponseEntity<AuthResponse> respondWithTokens(AuthResult result, HttpStatus status) {
    return ResponseEntity.status(status)
        .header(
            HttpHeaders.SET_COOKIE,
            refreshCookie(result.refreshTokenValue(), result.refreshTokenTtl()).toString())
        .body(new AuthResponse(result.accessToken(), result.user()));
  }

  /**
   * httpOnly keeps the token away from JS (XSS); the narrow path means the browser only sends it to
   * the auth endpoints, never with normal API calls.
   */
  private ResponseCookie refreshCookie(String value, Duration ttl) {
    return ResponseCookie.from(REFRESH_COOKIE, value)
        .httpOnly(true)
        .secure(authProperties.cookieSecure())
        .path("/api/v1/auth")
        .maxAge(ttl)
        .sameSite("Lax")
        .build();
  }

  private ResponseCookie clearedRefreshCookie() {
    return ResponseCookie.from(REFRESH_COOKIE, "")
        .httpOnly(true)
        .secure(authProperties.cookieSecure())
        .path("/api/v1/auth")
        .maxAge(0)
        .sameSite("Lax")
        .build();
  }
}
