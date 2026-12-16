package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;

public record FoodListingResponse(
		UUID id,
		UUID providerId,
		String title,
		String description,
		String ingredients,
		BigDecimal quantityTotal,
		BigDecimal quantityRemaining,
		String quantityUnit,
		Instant preparedAt,
		String storageConditions,
		Instant pickupDeadline,
		String pickupAddress,
		String pickupCity,
		BigDecimal pickupLatitude,
		BigDecimal pickupLongitude,
		boolean ingredientsDisclosed,
		boolean storageDetailsDisclosed,
		FoodListingStatus status,
		FoodEligibilityStatus eligibilityStatus,
		List<SuitabilityTag> suitability,
		Instant createdAt,
		Instant updatedAt) {

	public record SuitabilityTag(String animalCategory, String foodRequirement) {
	}
}
