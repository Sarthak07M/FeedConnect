package com.feedconnect.backend.delivery.dto;

import jakarta.validation.constraints.NotNull;

public record DeliveryAvailabilityRequest(@NotNull Boolean available) {
}
