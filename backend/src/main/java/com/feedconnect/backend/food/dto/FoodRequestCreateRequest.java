package com.feedconnect.backend.food.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record FoodRequestCreateRequest(
		@NotNull UUID requirementId,
		@NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal quantity) {
}
