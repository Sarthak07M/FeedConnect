package com.feedconnect.backend.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminFoodListingRow(
		UUID id,
		UUID providerId,
		String title,
		String status,
		String eligibilityStatus,
		BigDecimal quantityTotal,
		BigDecimal quantityRemaining,
		String quantityUnit,
		Instant pickupDeadline,
		Instant createdAt) {
}
