package com.peerprep.auth;

import com.github.f4b6a3.uuid.UuidCreator;
import com.peerprep.auth.dto.AuthResult;
import com.peerprep.auth.dto.LoginRequest;
import com.peerprep.auth.dto.RegisterRequest;
import com.peerprep.common.exception.EmailAlreadyRegisteredException;
import com.peerprep.common.exception.InvalidCredentialsException;
import com.peerprep.common.exception.InvalidRefreshTokenException;
import com.peerprep.user.User;
import com.peerprep.user.UserRepository;
import com.peerprep.user.dto.UserDto;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserRepository users;
  private final RefreshTokenRepository refreshTokens;
  private final JwtService jwtService;
  private final JwtProperties jwtProperties;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  @Transactional
  public AuthResult register(RegisterRequest request) {
    String email = request.email().toLowerCase();
    if (users.existsByEmail(email)) {
      throw new EmailAlreadyRegisteredException();
    }
    Instant now = clock.instant();
    // UUIDv7 is time-ordered, so primary-key index inserts stay append-only (unlike random v4).
    User user =
        new User(
            UuidCreator.getTimeOrderedEpoch(),
            email,
            passwordEncoder.encode(request.password()),
            request.displayName(),
            now);
    users.save(user);
    return issueTokens(user, now);
  }

  @Transactional
  public AuthResult login(LoginRequest request) {
    User user =
        users
            .findByEmail(request.email().toLowerCase())
            .orElseThrow(InvalidCredentialsException::new);
    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new InvalidCredentialsException();
    }
    return issueTokens(user, clock.instant());
  }

  /**
   * Rotation: every refresh consumes the presented token and issues a new one. Presenting a token
   * that was already consumed (revoked) is treated as theft — all of the user's active refresh
   * tokens are revoked, forcing re-login everywhere.
   */
  // [Spring] @Transactional rolls back on any RuntimeException by default (checked exceptions
  // do NOT roll back). Without noRollbackFor, the reuse-detection revocation below would be
  // rolled back by the very exception that reports it — the writes must survive the 401.
  @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
  public AuthResult refresh(String refreshTokenValue) {
    Instant now = clock.instant();
    RefreshToken stored =
        refreshTokens
            .findByTokenHash(hash(refreshTokenValue))
            .orElseThrow(InvalidRefreshTokenException::new);
    if (stored.isRevoked()) {
      refreshTokens.revokeAllActiveForUser(stored.getUserId(), now);
      throw new InvalidRefreshTokenException();
    }
    if (stored.isExpired(now)) {
      throw new InvalidRefreshTokenException();
    }
    User user = users.findById(stored.getUserId()).orElseThrow(InvalidRefreshTokenException::new);
    AuthResult result = issueTokens(user, now);
    // issueTokens saved the successor as the user's newest token; link the chain for audit.
    refreshTokens
        .findByTokenHash(hash(result.refreshTokenValue()))
        .ifPresent(successor -> stored.markReplacedBy(successor.getId(), now));
    return result;
  }

  @Transactional
  public void logout(String refreshTokenValue) {
    refreshTokens
        .findByTokenHash(hash(refreshTokenValue))
        .ifPresent(token -> token.revoke(clock.instant()));
  }

  private AuthResult issueTokens(User user, Instant now) {
    String refreshValue = newOpaqueToken();
    refreshTokens.save(
        new RefreshToken(
            UuidCreator.getTimeOrderedEpoch(),
            user.getId(),
            hash(refreshValue),
            now.plus(jwtProperties.refreshTokenTtl()),
            now));
    String accessToken = jwtService.issueAccessToken(user.getId(), user.getEmail());
    return new AuthResult(
        accessToken, refreshValue, jwtProperties.refreshTokenTtl(), UserDto.from(user));
  }

  /** 256 bits of randomness, URL-safe; the client never sees anything derivable from the hash. */
  private String newOpaqueToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** SHA-256 (not bcrypt): we need a deterministic value to look the token up by. */
  private String hash(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      // [Java 21] HexFormat (Java 17) converts bytes to hex in one call. Java 8 equivalent:
      // a manual loop with String.format("%02x", b).
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }
}
