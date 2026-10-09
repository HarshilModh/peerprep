package com.peerprep.auth;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Issues and verifies short-lived HS256 access tokens. Refresh tokens are NOT JWTs. */
@Service
public class JwtService {

  private final SecretKey key;
  private final JwtProperties properties;
  private final Clock clock;

  public JwtService(JwtProperties properties, Clock clock) {
    this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    this.properties = properties;
    this.clock = clock;
  }

  public String issueAccessToken(UUID userId, String email) {
    Instant now = clock.instant();
    return Jwts.builder()
        .subject(userId.toString())
        .claim("email", email)
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.accessTokenTtl())))
        .signWith(key)
        .compact();
  }

  /**
   * Verifies signature and expiry, returning the user id from the subject claim.
   *
   * @throws JwtException if the token is malformed, tampered with, or expired
   */
  public UUID parseUserId(String token) {
    String subject =
        Jwts.parser()
            // jjwt's own Clock seam, wired to ours so expiry is testable.
            .clock(() -> Date.from(clock.instant()))
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload()
            .getSubject();
    return UUID.fromString(subject);
  }
}
