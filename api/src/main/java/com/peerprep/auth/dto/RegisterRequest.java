package com.peerprep.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank @Email String email,
    // bcrypt truncates input beyond 72 bytes, so cap the password there.
    @NotBlank @Size(min = 8, max = 72) String password,
    @NotBlank @Size(max = 50) String displayName) {}
