package com.feedconnect.backend.food.service;

import java.time.Clock;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.dto.FoodDiscoveryItem;
import com.feedconnect.backend.food.dto.FoodDiscoveryPage;
import com.feedconnect.backend.food.dto.FoodListingResponse;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.recipients.service.DistanceCalculator;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.entity.UserProfile;
import com.feedconnect.backend.users.repository.UserProfileRepository;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FoodDiscoveryService {

	private static final int MAX_PAGE_SIZE = 50;

	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final FoodListingRepository listingRepository;
	private final FoodSafetyEligibilityService eligibilityService;
	private final Clock clock;

	public FoodDiscoveryService(
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			FoodListingRepository listingRepository,
			FoodSafetyEligibilityService eligibilityService,
			Clock clock) {
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.listingRepository = listingRepository;
		this.eligibilityService = eligibilityService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public FoodDiscoveryPage discover(UUID recipientId, int page, int size) {
		User recipient = userRepository.findById(recipientId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (recipient.getRole() != UserRole.ANIMAL_NGO
				&& recipient.getRole() != UserRole.INDIVIDUAL_FEEDER) {
			throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Recipient access is required.");
		}
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
		eligibilityService.requireDevelopmentPolicy();
		UserProfile profile = userProfileRepository.findById(recipientId)
				.filter(item -> item.getVerificationStatus() == ProfileVerificationStatus.VERIFIED)
				.orElseThrow(this::recipientNotVerified);
		if (profile.getLatitude() == null || profile.getLongitude() == null) {
			throw new ApiException(HttpStatus.CONFLICT, "recipient_location_required",
					"Verified recipient coordinates are required for location-based discovery.");
		}

		Page<FoodListing> results = listingRepository.findDiscoverableForRecipient(
				recipientId,
				profile.getLatitude(),
				profile.getLongitude(),
				clock.instant(),
				PageRequest.of(page, size));
		List<FoodDiscoveryItem> content = results.getContent().stream()
				.map(listing -> discoveryItem(listing, profile))
				.toList();
		return new FoodDiscoveryPage(
				content,
				results.getNumber(),
				results.getSize(),
				results.getTotalElements(),
				results.getTotalPages(),
				results.isLast());
	}

	private FoodDiscoveryItem discoveryItem(FoodListing listing, UserProfile recipientProfile) {
		return new FoodDiscoveryItem(
				listing.getId(),
				listing.getTitle(),
				listing.getDescription(),
				listing.getIngredients(),
				listing.getQuantityRemaining(),
				listing.getQuantityUnit(),
				listing.getPickupDeadline(),
				listing.getPickupCity(),
				listing.getStatus(),
				listing.getEligibilityStatus(),
				DistanceCalculator.kilometers(
						recipientProfile.getLatitude(),
						recipientProfile.getLongitude(),
						listing.getPickupLatitude(),
						listing.getPickupLongitude()),
				listing.getPickupLatitude().setScale(2, RoundingMode.HALF_UP),
				listing.getPickupLongitude().setScale(2, RoundingMode.HALF_UP),
				listing.getSuitability().stream()
						.map(tag -> new FoodListingResponse.SuitabilityTag(
								tag.getAnimalCategory(), tag.getFoodRequirement()))
						.toList());
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException recipientNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
				"A verified recipient profile is required for discovery.");
	}
}
