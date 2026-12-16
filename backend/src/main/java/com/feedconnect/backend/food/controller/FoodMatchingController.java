package com.feedconnect.backend.food.controller;

import java.util.UUID;

import com.feedconnect.backend.food.dto.FoodMatchCandidatePage;
import com.feedconnect.backend.food.service.FoodMatchingService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/food-listings/{listingId}/matches")
public class FoodMatchingController {

	private final FoodMatchingService matchingService;

	public FoodMatchingController(FoodMatchingService matchingService) {
		this.matchingService = matchingService;
	}

	@GetMapping
	FoodMatchCandidatePage candidates(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return matchingService.candidates(userId(jwt), listingId, page, size);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
