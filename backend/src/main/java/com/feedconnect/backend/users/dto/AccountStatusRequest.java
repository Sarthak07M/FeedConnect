package com.feedconnect.backend.users.dto;

import com.feedconnect.backend.users.domain.AccountStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AccountStatusRequest(
		@NotNull AccountStatus status,
		@NotBlank @Size(max = 500) String reason) {
}
