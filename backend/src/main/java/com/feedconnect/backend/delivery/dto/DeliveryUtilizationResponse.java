package com.feedconnect.backend.delivery.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.FoodUtilizationStatus;

public record DeliveryUtilizationResponse(
		UUID id,
		UUID assignmentId,
		UUID recipientId,
		FoodUtilizationStatus status,
		BigDecimal quantityReceived,
		BigDecimal quantityUtilized,
		String notes,
		Instant reportedAt) {
}
