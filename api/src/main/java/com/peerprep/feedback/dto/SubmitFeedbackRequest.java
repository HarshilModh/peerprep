package com.peerprep.feedback.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitFeedbackRequest(
    @Min(1) @Max(5) int rating,
    @NotBlank @Size(max = 2000) String strengths,
    @NotBlank @Size(max = 2000) String improvements) {}
