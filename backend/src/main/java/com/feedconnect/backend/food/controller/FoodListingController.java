package com.feedconnect.backend.food.controller;

import java.util.UUID;

import com.feedconnect.backend.food.dto.FoodListingPage;
import com.feedconnect.backend.food.dto.FoodListingRequest;
import com.feedconnect.backend.food.dto.FoodListingResponse;
import com.feedconnect.backend.food.service.FoodListingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/food-listings")
public class FoodListingController {

	private final FoodListingService foodListingService;

	public FoodListingController(FoodListingService foodListingService) {
		this.foodListingService = foodListingService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	FoodListingResponse create(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody FoodListingRequest request) {
		return foodListingService.create(userId(jwt), request);
	}

	@GetMapping("/mine")
	FoodListingPage mine(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return foodListingService.myListings(userId(jwt), page, size);
	}

	@GetMapping("/{listingId}")
	FoodListingResponse getMine(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId) {
		return foodListingService.getMine(userId(jwt), listingId);
	}

	@PutMapping("/{listingId}")
	FoodListingResponse update(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId,
			@Valid @RequestBody FoodListingRequest request) {
		return foodListingService.update(userId(jwt), listingId, request);
	}

	@PostMapping("/{listingId}/publish")
	FoodListingResponse publish(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId) {
		return foodListingService.publish(userId(jwt), listingId);
	}

	@PostMapping("/{listingId}/withdraw")
	FoodListingResponse withdraw(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId) {
		return foodListingService.withdraw(userId(jwt), listingId);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
