package com.peerprep.matching;

import com.peerprep.matching.dto.JoinQueueRequest;
import com.peerprep.matching.dto.MatchingStatusDto;
import com.peerprep.matching.dto.QueueStatsDto;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class MatchingController {

  private final MatchingService matchingService;

  @PostMapping("/queue-entries")
  public ResponseEntity<MatchingStatusDto> join(
      Authentication authentication, @RequestBody(required = false) JoinQueueRequest request) {
    MatchingStatusDto status = matchingService.joinQueue(currentUserId(authentication), request);
    return ResponseEntity.status(HttpStatus.CREATED).body(status);
  }

  @DeleteMapping("/queue-entries/current")
  public ResponseEntity<Void> leave(Authentication authentication) {
    matchingService.leaveQueue(currentUserId(authentication));
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/matching/status")
  public MatchingStatusDto status(Authentication authentication) {
    return matchingService.status(currentUserId(authentication));
  }

  @GetMapping("/queue-stats")
  public QueueStatsDto queueStats() {
    return matchingService.queueStats();
  }

  private UUID currentUserId(Authentication authentication) {
    return UUID.fromString(authentication.getName());
  }
}
