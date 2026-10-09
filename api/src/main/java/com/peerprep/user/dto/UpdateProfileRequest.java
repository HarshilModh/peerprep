package com.peerprep.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// [Java 21] validation annotations on record components apply to the generated constructor
// parameters; @Valid in the controller triggers them on deserialization.
public record UpdateProfileRequest(@NotBlank @Size(max = 50) String displayName) {}
