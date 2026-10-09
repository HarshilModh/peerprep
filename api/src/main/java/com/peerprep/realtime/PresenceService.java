package com.peerprep.realtime;

import java.time.Duration;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Presence = a Redis key with a TTL. The client heartbeats every ~10s; if it stops (tab closed,
 * network gone), the key expires by itself — no cleanup job, works across instances.
 */
@Service
@RequiredArgsConstructor
public class PresenceService {

  private static final Duration PRESENCE_TTL = Duration.ofSeconds(30);

  private final StringRedisTemplate redis;

  public void heartbeat(UUID userId) {
    redis.opsForValue().set(key(userId), "1", PRESENCE_TTL);
  }

  public boolean isOnline(UUID userId) {
    return Boolean.TRUE.equals(redis.hasKey(key(userId)));
  }

  /** Batch presence check: one MGET round trip instead of one EXISTS per user. */
  public Set<UUID> onlineAmong(Collection<UUID> userIds) {
    List<UUID> ids = List.copyOf(new HashSet<>(userIds));
    if (ids.isEmpty()) {
      return Set.of();
    }
    List<String> values = redis.opsForValue().multiGet(ids.stream().map(this::key).toList());
    Set<UUID> online = new HashSet<>();
    for (int i = 0; i < ids.size(); i++) {
      if (values != null && values.get(i) != null) {
        online.add(ids.get(i));
      }
    }
    return online;
  }

  private String key(UUID userId) {
    return "presence:" + userId;
  }
}
