package com.peerprep.session;

import com.peerprep.session.dto.SessionDto;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessions")
@RequiredArgsConstructor
public class SessionController {

  private final SessionService sessionService;

  @GetMapping
  public List<SessionDto> history(
      Authentication authentication,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return sessionService.history(currentUserId(authentication), page, size);
  }

  @GetMapping("/{id}")
  public SessionDto get(Authentication authentication, @PathVariable UUID id) {
    return sessionService.get(id, currentUserId(authentication));
  }

  @PostMapping("/{id}/accept")
  public SessionDto accept(Authentication authentication, @PathVariable UUID id) {
    return sessionService.accept(id, currentUserId(authentication));
  }

  @PostMapping("/{id}/decline")
  public SessionDto decline(Authentication authentication, @PathVariable UUID id) {
    return sessionService.decline(id, currentUserId(authentication));
  }

  @PostMapping("/{id}/complete")
  public SessionDto complete(Authentication authentication, @PathVariable UUID id) {
    return sessionService.complete(id, currentUserId(authentication));
  }

  /** Starts the next interview round (roles swap). Idempotent once on the last round. */
  @PostMapping("/{id}/rounds")
  public SessionDto nextRound(Authentication authentication, @PathVariable UUID id) {
    return sessionService.startNextRound(id, currentUserId(authentication));
  }

  private UUID currentUserId(Authentication authentication) {
    return UUID.fromString(authentication.getName());
  }
}
