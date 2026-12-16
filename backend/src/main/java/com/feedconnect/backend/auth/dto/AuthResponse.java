package com.feedconnect.backend.auth.dto;

import java.time.Instant;

import com.feedconnect.backend.users.dto.UserResponse;

public record AuthResponse(
		UserResponse user,
		String tokenType,
		String accessToken,
		Instant accessTokenExpiresAt,
		String refreshToken,
		Instant refreshTokenExpiresAt) {
}
