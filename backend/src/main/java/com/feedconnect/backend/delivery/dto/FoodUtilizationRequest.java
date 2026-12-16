package com.feedconnect.backend.delivery.dto;

import java.math.BigDecimal;

import com.feedconnect.backend.delivery.domain.FoodUtilizationStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record FoodUtilizationRequest(
		@NotNull FoodUtilizationStatus status,
		@NotNull @PositiveOrZero @Digits(integer = 9, fraction = 3) BigDecimal quantityUtilized,
		@Size(max = 500) String notes) {
}
