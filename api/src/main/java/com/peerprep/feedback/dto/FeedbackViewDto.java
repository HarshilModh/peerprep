package com.peerprep.feedback.dto;

import com.peerprep.feedback.SynthesisStatus;

/**
 * What a participant sees: their partner's feedback about them is revealed only once BOTH sides
 * have submitted (no peeking before committing your own).
 */
public record FeedbackViewDto(
    boolean youSubmitted,
    boolean partnerSubmitted,
    ReceivedFeedback received,
    SynthesisStatus synthesisStatus,
    String summary,
    String actionItems) {

  public record ReceivedFeedback(int rating, String strengths, String improvements) {}
}
