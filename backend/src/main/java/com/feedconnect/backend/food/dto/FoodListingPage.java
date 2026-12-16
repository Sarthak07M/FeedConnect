package com.feedconnect.backend.food.dto;

import java.util.List;

public record FoodListingPage(
		List<FoodListingResponse> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
