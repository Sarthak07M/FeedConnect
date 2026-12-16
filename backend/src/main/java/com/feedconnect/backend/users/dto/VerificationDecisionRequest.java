package com.feedconnect.backend.users.dto;

import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerificationDecisionRequest(
		@NotNull ProfileVerificationStatus status,
		@Size(max = 500) String reason) {
}
