package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record FoodListingRequest(
		@NotBlank @Size(max = 150) String title,
		@Size(max = 1000) String description,
		@NotBlank String ingredients,
		@NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal quantity,
		@NotBlank @Size(max = 24) @Pattern(regexp = "^[A-Za-z0-9_-]+$") String quantityUnit,
		@NotNull Instant preparedAt,
		@NotBlank @Size(max = 500) String storageConditions,
		@NotNull Instant pickupDeadline,
		@NotNull Boolean ingredientsDisclosed,
		@NotNull Boolean storageDetailsDisclosed,
		@NotEmpty List<@Valid SuitabilityTagRequest> suitability) {

	public record SuitabilityTagRequest(
			@NotBlank @Size(max = 80) @Pattern(regexp = "^[\\p{L}\\p{N} _-]+$") String animalCategory,
			@NotBlank @Size(max = 80) @Pattern(regexp = "^[\\p{L}\\p{N} _-]+$") String foodRequirement) {
	}
}
