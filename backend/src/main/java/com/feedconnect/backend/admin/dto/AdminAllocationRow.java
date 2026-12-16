package com.feedconnect.backend.admin.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminAllocationRow(
		UUID id,
		UUID listingId,
		UUID recipientId,
		String listingTitle,
		String status,
		BigDecimal quantityReserved,
		String quantityUnit,
		Instant createdAt) {
}
