package com.peerprep.user.dto;

import com.peerprep.user.User;
import java.time.Instant;

// [Java 21] record = immutable data class; auto-generates constructor, accessors,
// equals/hashCode/toString. Java 8 equivalent: a ~40-line POJO or Lombok @Value.
public record UserDto(String id, String email, String displayName, Instant createdAt) {

  public static UserDto from(User user) {
    return new UserDto(
        user.getId().toString(), user.getEmail(), user.getDisplayName(), user.getCreatedAt());
  }
}
