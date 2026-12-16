package com.feedconnect.backend.users.dto;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.domain.UserRole;

public record ProfileVerificationQueueItem(
		UUID userId,
		String email,
		UserRole role,
		String contactName,
		String city,
		boolean profileComplete,
		ProfileVerificationStatus verificationStatus,
		Instant updatedAt) {
}
