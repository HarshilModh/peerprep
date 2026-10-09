package com.peerprep.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

// [Spring] Spring Data JPA generates the implementation at runtime: method names like
// findByEmail are parsed into queries (SELECT ... WHERE email = ?). No SQL written here.
public interface UserRepository extends JpaRepository<User, UUID> {

  Optional<User> findByEmail(String email);

  boolean existsByEmail(String email);
}
