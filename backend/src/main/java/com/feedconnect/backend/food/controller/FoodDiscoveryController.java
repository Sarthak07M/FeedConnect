package com.feedconnect.backend.food.controller;

import java.util.UUID;

import com.feedconnect.backend.food.dto.FoodDiscoveryPage;
import com.feedconnect.backend.food.service.FoodDiscoveryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/food-listings/discover")
public class FoodDiscoveryController {

	private final FoodDiscoveryService discoveryService;

	public FoodDiscoveryController(FoodDiscoveryService discoveryService) {
		this.discoveryService = discoveryService;
	}

	@GetMapping
	FoodDiscoveryPage discover(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return discoveryService.discover(userId(jwt), page, size);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
