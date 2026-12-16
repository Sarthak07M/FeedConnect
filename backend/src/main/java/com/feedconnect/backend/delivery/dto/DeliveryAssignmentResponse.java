package com.feedconnect.backend.delivery.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;

public record DeliveryAssignmentResponse(
		UUID id,
		UUID allocationId,
		UUID listingId,
		UUID recipientId,
		UUID partnerId,
		DeliveryAssignmentStatus status,
		BigDecimal quantityReserved,
		String quantityUnit,
		BigDecimal pickupLatitude,
		BigDecimal pickupLongitude,
		BigDecimal destinationLatitude,
		BigDecimal destinationLongitude,
		String pickupCity,
		String destinationCity,
		String pickupAddress,
		String destinationAddress,
		Instant pickupDeadline,
		Instant assignedAt,
		Instant pickedUpAt,
		Instant deliveredAt,
		BigDecimal quantityDelivered,
		Instant createdAt,
		Instant updatedAt) {
}
