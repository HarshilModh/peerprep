package com.peerprep.interview.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * @param baseVersion the pad version this edit was based on (optimistic concurrency)
 */
public record UpdatePadRequest(
    @NotNull @Size(max = 50_000) String content, @PositiveOrZero long baseVersion) {}
