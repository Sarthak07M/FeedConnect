package com.feedconnect.backend.food.controller;

import java.util.UUID;

import com.feedconnect.backend.food.dto.FoodRequestCreateRequest;
import com.feedconnect.backend.food.dto.FoodRequestDecisionRequest;
import com.feedconnect.backend.food.dto.FoodRequestPage;
import com.feedconnect.backend.food.dto.FoodRequestResponse;
import com.feedconnect.backend.food.service.FoodRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FoodRequestController {

	private final FoodRequestService requestService;

	public FoodRequestController(FoodRequestService requestService) {
		this.requestService = requestService;
	}

	@PostMapping("/api/v1/food-listings/{listingId}/requests")
	@ResponseStatus(HttpStatus.CREATED)
	FoodRequestResponse createRequest(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID listingId,
			@Valid @RequestBody FoodRequestCreateRequest request) {
		return requestService.createRequest(userId(jwt), listingId, request);
	}

	@GetMapping("/api/v1/recipients/me/requests")
	FoodRequestPage myRequests(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return requestService.myRequests(userId(jwt), page, size);
	}

	@GetMapping("/api/v1/providers/me/requests")
	FoodRequestPage providerRequests(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return requestService.providerRequests(userId(jwt), page, size);
	}

	@PostMapping("/api/v1/food-requests/{requestId}/accept")
	FoodRequestResponse accept(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID requestId) {
		return requestService.accept(userId(jwt), requestId);
	}

	@PostMapping("/api/v1/food-requests/{requestId}/reject")
	FoodRequestResponse reject(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID requestId,
			@Valid @RequestBody FoodRequestDecisionRequest decision) {
		return requestService.reject(userId(jwt), requestId, decision);
	}

	@PostMapping("/api/v1/food-requests/{requestId}/cancel")
	FoodRequestResponse cancel(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID requestId) {
		return requestService.cancel(userId(jwt), requestId);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
