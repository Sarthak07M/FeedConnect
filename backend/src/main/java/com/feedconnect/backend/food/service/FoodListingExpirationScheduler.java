package com.feedconnect.backend.food.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class FoodListingExpirationScheduler {

	private final FoodListingService foodListingService;

	public FoodListingExpirationScheduler(FoodListingService foodListingService) {
		this.foodListingService = foodListingService;
	}

	@Scheduled(fixedDelayString = "${feedconnect.food.expiration-delay-ms:60000}")
	public void expireDueListings() {
		foodListingService.expireDueListings();
	}
}
