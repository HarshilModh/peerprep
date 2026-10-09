package com.peerprep.interview.dto;

import java.time.Instant;

/**
 * @param editable true only for this round's candidate while the round is live
 */
public record PadDto(
    int round, String content, long version, Instant updatedAt, boolean editable) {}
