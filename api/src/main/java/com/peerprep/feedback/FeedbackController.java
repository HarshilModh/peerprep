package com.peerprep.feedback;

import com.peerprep.feedback.dto.FeedbackViewDto;
import com.peerprep.feedback.dto.SubmitFeedbackRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/feedback")
@RequiredArgsConstructor
public class FeedbackController {

  private final FeedbackService feedbackService;

  @PostMapping
  public ResponseEntity<Void> submit(
      Authentication authentication,
      @PathVariable UUID sessionId,
      @Valid @RequestBody SubmitFeedbackRequest request) {
    feedbackService.submit(sessionId, UUID.fromString(authentication.getName()), request);
    return ResponseEntity.status(HttpStatus.CREATED).build();
  }

  @GetMapping
  public FeedbackViewDto view(Authentication authentication, @PathVariable UUID sessionId) {
    return feedbackService.view(sessionId, UUID.fromString(authentication.getName()));
  }
}
