package com.feedconnect.backend.delivery.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DeliveryConfirmationRequest(
		@NotBlank @Pattern(regexp = "^[0-9]{6}$") String code,
		@NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal quantityDelivered,
		@Size(max = 500) String notes) {
}
