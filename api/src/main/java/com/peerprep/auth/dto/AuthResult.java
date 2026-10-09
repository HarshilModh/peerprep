package com.peerprep.auth.dto;

import com.peerprep.user.dto.UserDto;
import java.time.Duration;

/** Internal service result; the controller splits it into body (access) and cookie (refresh). */
public record AuthResult(
    String accessToken, String refreshTokenValue, Duration refreshTokenTtl, UserDto user) {}
