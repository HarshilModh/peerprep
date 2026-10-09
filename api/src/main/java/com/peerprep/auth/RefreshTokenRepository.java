package com.peerprep.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

  Optional<RefreshToken> findByTokenHash(String tokenHash);

  // [Spring] @Modifying marks this JPQL as an UPDATE (not a SELECT); it runs as one bulk
  // statement in the surrounding @Transactional and returns the affected row count.
  @Modifying
  @Query(
      """
      update RefreshToken rt
         set rt.revokedAt = :now
       where rt.userId = :userId
         and rt.revokedAt is null
      """)
  int revokeAllActiveForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
