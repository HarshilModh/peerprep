package com.peerprep.realtime;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/presence")
@RequiredArgsConstructor
public class PresenceController {

  private final PresenceService presenceService;

  @PostMapping("/heartbeat")
  public ResponseEntity<Void> heartbeat(Authentication authentication) {
    presenceService.heartbeat(UUID.fromString(authentication.getName()));
    return ResponseEntity.noContent().build();
  }
}
