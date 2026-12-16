package com.feedconnect.backend.users.dto;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;

public record UserResponse(UUID id, String email, UserRole role, AccountStatus status, Instant createdAt) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getRole(), user.getStatus(), user.getCreatedAt());
	}
}
