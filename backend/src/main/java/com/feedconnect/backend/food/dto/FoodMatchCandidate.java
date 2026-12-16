package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record FoodMatchCandidate(
		UUID recipientId,
		UUID requirementId,
		String animalCategory,
		String foodRequirement,
		BigDecimal capacityRemaining,
		String capacityUnit,
		double distanceKm) {
}
