package com.feedconnect.backend.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeliveryAssignmentDecisionRequest(
		@NotBlank @Size(max = 500) String reason) {
}
