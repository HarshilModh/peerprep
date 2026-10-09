package com.peerprep.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;

/**
 * One row per issued refresh token; only the SHA-256 hash of the opaque token value is stored.
 * Rotation chain: when a token is used, it is revoked and {@code replacedBy} points at its
 * successor — presenting an already-revoked token means theft/replay (reuse detection).
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
public class RefreshToken {

  @Id private UUID id;

  @Column(nullable = false)
  private UUID userId;

  @Column(nullable = false, unique = true)
  private String tokenHash;

  @Column(nullable = false)
  private Instant expiresAt;

  private Instant revokedAt;

  private UUID replacedBy;

  @Column(nullable = false)
  private Instant createdAt;

  protected RefreshToken() {
    // JPA
  }

  public RefreshToken(UUID id, UUID userId, String tokenHash, Instant expiresAt, Instant now) {
    this.id = id;
    this.userId = userId;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.createdAt = now;
  }

  public boolean isRevoked() {
    return revokedAt != null;
  }

  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }

  public void revoke(Instant now) {
    this.revokedAt = now;
  }

  public void markReplacedBy(UUID successorId, Instant now) {
    revoke(now);
    this.replacedBy = successorId;
  }
}
