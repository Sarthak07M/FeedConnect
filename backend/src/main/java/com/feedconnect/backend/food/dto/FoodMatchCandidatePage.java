package com.feedconnect.backend.food.dto;

import java.util.List;

public record FoodMatchCandidatePage(
		List<FoodMatchCandidate> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
