package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodRequestStatus;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.delivery.domain.FoodUtilizationStatus;

public record FoodRequestResponse(
		UUID id,
		UUID listingId,
		UUID recipientId,
		UUID requirementId,
		BigDecimal requestedQuantity,
		String quantityUnit,
		FoodRequestStatus status,
		UUID allocationId,
		FoodAllocationStatus allocationStatus,
		BigDecimal quantityReserved,
		UUID deliveryAssignmentId,
		DeliveryAssignmentStatus deliveryAssignmentStatus,
		BigDecimal quantityDelivered,
		FoodUtilizationStatus utilizationStatus,
		BigDecimal quantityUtilized,
		Instant createdAt,
		Instant updatedAt) {
}
