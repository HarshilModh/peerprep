package com.peerprep.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

  private static final Instant NOW = Instant.parse("2026-06-11T12:00:00Z");
  private static final JwtProperties PROPERTIES =
      new JwtProperties(
          "unit-test-secret-0123456789abcdef0123456789abcdef",
          Duration.ofMinutes(15),
          Duration.ofDays(7));

  private final JwtService service = serviceAt(NOW);

  private static JwtService serviceAt(Instant instant) {
    return new JwtService(PROPERTIES, Clock.fixed(instant, ZoneOffset.UTC));
  }

  @Test
  void parseUserId_freshToken_roundTripsUserId() {
    UUID userId = UUID.randomUUID();

    String token = service.issueAccessToken(userId, "user@test.dev");

    assertThat(service.parseUserId(token)).isEqualTo(userId);
  }

  @Test
  void parseUserId_tokenPastTtl_throwsExpired() {
    String token = service.issueAccessToken(UUID.randomUUID(), "user@test.dev");

    JwtService sixteenMinutesLater = serviceAt(NOW.plus(Duration.ofMinutes(16)));

    assertThatThrownBy(() -> sixteenMinutesLater.parseUserId(token))
        .isInstanceOf(ExpiredJwtException.class);
  }

  @Test
  void parseUserId_tokenSignedWithDifferentSecret_throws() {
    JwtService otherService =
        new JwtService(
            new JwtProperties(
                "another-secret-entirely-0123456789abcdef01234567",
                Duration.ofMinutes(15),
                Duration.ofDays(7)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    String forged = otherService.issueAccessToken(UUID.randomUUID(), "user@test.dev");

    assertThatThrownBy(() -> service.parseUserId(forged)).isInstanceOf(JwtException.class);
  }
}
