package com.feedconnect.backend.food.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FoodRequestDecisionRequest(@NotBlank @Size(max = 500) String reason) {
}
