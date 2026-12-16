package com.feedconnect.backend.recipients.dto;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RecipientRequirementsUpdateRequest(
		@NotNull @Size(max = 20) List<@Valid Requirement> requirements) {

	public record Requirement(
			@NotBlank @Size(max = 80) @Pattern(regexp = "^[\\p{L}\\p{N} _-]+$") String animalCategory,
			@NotBlank @Size(max = 80) @Pattern(regexp = "^[\\p{L}\\p{N} _-]+$") String foodRequirement,
			@NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal capacity,
			@NotBlank @Size(max = 24) @Pattern(regexp = "^[A-Za-z0-9_-]+$") String capacityUnit,
			boolean available,
			@Size(max = 500) String availabilityNotes) {
	}
}
