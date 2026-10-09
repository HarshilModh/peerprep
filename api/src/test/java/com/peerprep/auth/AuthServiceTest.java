package com.peerprep.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.peerprep.auth.dto.LoginRequest;
import com.peerprep.auth.dto.RegisterRequest;
import com.peerprep.common.exception.EmailAlreadyRegisteredException;
import com.peerprep.common.exception.InvalidCredentialsException;
import com.peerprep.common.exception.InvalidRefreshTokenException;
import com.peerprep.user.User;
import com.peerprep.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  private static final Instant NOW = Instant.parse("2026-06-11T12:00:00Z");

  @Mock private UserRepository users;
  @Mock private RefreshTokenRepository refreshTokens;
  @Mock private PasswordEncoder passwordEncoder;

  private AuthService authService;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    JwtProperties properties =
        new JwtProperties(
            "unit-test-secret-0123456789abcdef0123456789abcdef",
            Duration.ofMinutes(15),
            Duration.ofDays(7));
    authService =
        new AuthService(
            users,
            refreshTokens,
            new JwtService(properties, clock),
            properties,
            passwordEncoder,
            clock);
  }

  @Test
  void register_emailAlreadyTaken_throwsConflictAndSavesNothing() {
    when(users.existsByEmail("taken@test.dev")).thenReturn(true);

    assertThatThrownBy(
            () ->
                authService.register(
                    new RegisterRequest("taken@test.dev", "password123", "Test User")))
        .isInstanceOf(EmailAlreadyRegisteredException.class);

    verify(users, never()).save(any());
  }

  @Test
  void login_wrongPassword_throwsInvalidCredentials() {
    User user = new User(UUID.randomUUID(), "user@test.dev", "$bcrypt-hash", "Test User", NOW);
    when(users.findByEmail("user@test.dev")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrong-password", "$bcrypt-hash")).thenReturn(false);

    assertThatThrownBy(() -> authService.login(new LoginRequest("user@test.dev", "wrong-password")))
        .isInstanceOf(InvalidCredentialsException.class);
  }

  @Test
  void refresh_unknownToken_throwsInvalidRefreshToken() {
    when(refreshTokens.findByTokenHash(anyString())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> authService.refresh("no-such-token"))
        .isInstanceOf(InvalidRefreshTokenException.class);
  }

  @Test
  void refresh_alreadyConsumedToken_revokesAllTokensForUser() {
    UUID userId = UUID.randomUUID();
    RefreshToken consumed =
        new RefreshToken(UUID.randomUUID(), userId, "hash", NOW.plus(Duration.ofDays(7)), NOW);
    consumed.revoke(NOW.minus(Duration.ofMinutes(5)));
    when(refreshTokens.findByTokenHash(anyString())).thenReturn(Optional.of(consumed));

    assertThatThrownBy(() -> authService.refresh("stolen-token"))
        .isInstanceOf(InvalidRefreshTokenException.class);

    // Reuse detection: the whole family dies, forcing re-login everywhere.
    verify(refreshTokens).revokeAllActiveForUser(eq(userId), any(Instant.class));
  }
}
