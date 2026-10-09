package com.peerprep.interview;

import com.peerprep.interview.dto.PadDto;
import com.peerprep.interview.dto.UpdatePadRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/pads/{round}")
@RequiredArgsConstructor
public class PadController {

  private final PadService padService;

  @GetMapping
  public PadDto get(
      Authentication authentication, @PathVariable UUID sessionId, @PathVariable int round) {
    return padService.get(sessionId, round, UUID.fromString(authentication.getName()));
  }

  @PutMapping
  public PadDto update(
      Authentication authentication,
      @PathVariable UUID sessionId,
      @PathVariable int round,
      @Valid @RequestBody UpdatePadRequest request) {
    return padService.update(sessionId, round, UUID.fromString(authentication.getName()), request);
  }
}
