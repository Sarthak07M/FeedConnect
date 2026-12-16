package com.feedconnect.backend.delivery.dto;

import java.time.Instant;
import java.util.UUID;

public record DeliveryAvailabilityResponse(UUID partnerId, boolean available, Instant updatedAt) {
}
