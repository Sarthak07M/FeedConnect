package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;

public record FoodDiscoveryItem(
		UUID id,
		String title,
		String description,
		String ingredients,
		BigDecimal quantityRemaining,
		String quantityUnit,
		Instant pickupDeadline,
		String pickupCity,
		FoodListingStatus status,
		FoodEligibilityStatus eligibilityStatus,
		double distanceKm,
		BigDecimal pickupLatitude,
		BigDecimal pickupLongitude,
		List<FoodListingResponse.SuitabilityTag> suitability) {
}
