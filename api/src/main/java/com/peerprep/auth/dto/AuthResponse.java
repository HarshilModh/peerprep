package com.peerprep.auth.dto;

import com.peerprep.user.dto.UserDto;

/** What the client receives in the body; the refresh token travels only in an httpOnly cookie. */
public record AuthResponse(String accessToken, UserDto user) {}
