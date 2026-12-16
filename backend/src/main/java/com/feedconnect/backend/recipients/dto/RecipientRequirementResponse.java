package com.feedconnect.backend.recipients.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RecipientRequirementResponse(
		UUID id,
		String animalCategory,
		String foodRequirement,
		BigDecimal capacity,
		String capacityUnit,
		boolean available,
		String availabilityNotes,
		Instant createdAt,
		Instant updatedAt) {
}
