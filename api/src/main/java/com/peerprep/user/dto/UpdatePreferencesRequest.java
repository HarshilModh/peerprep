package com.peerprep.user.dto;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;

public record UpdatePreferencesRequest(
    @NotNull Topic topic,
    @NotNull Difficulty difficulty,
    @NotNull ProgrammingLanguage language,
    @NotBlank String timezone,
    @NotNull LocalTime windowStart,
    @NotNull LocalTime windowEnd) {}
