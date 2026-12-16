package com.feedconnect.backend.food.service;

import java.time.Clock;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.food.dto.FoodMatchCandidate;
import com.feedconnect.backend.food.dto.FoodMatchCandidatePage;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.recipients.repository.FoodMatchCandidateProjection;
import com.feedconnect.backend.recipients.repository.RecipientRequirementRepository;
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
public class FoodMatchingService {

	private static final int MAX_PAGE_SIZE = 50;

	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final FoodListingRepository listingRepository;
	private final RecipientRequirementRepository requirementRepository;
	private final FoodSafetyEligibilityService eligibilityService;
	private final Clock clock;

	public FoodMatchingService(
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			FoodListingRepository listingRepository,
			RecipientRequirementRepository requirementRepository,
			FoodSafetyEligibilityService eligibilityService,
			Clock clock) {
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.listingRepository = listingRepository;
		this.requirementRepository = requirementRepository;
		this.eligibilityService = eligibilityService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public FoodMatchCandidatePage candidates(UUID providerId, UUID listingId, int page, int size) {
		User provider = userRepository.findById(providerId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (provider.getRole() != UserRole.FOOD_PROVIDER) {
			throw forbidden();
		}
		UserProfile profile = userProfileRepository.findById(providerId)
				.filter(item -> item.getVerificationStatus() == ProfileVerificationStatus.VERIFIED)
				.orElseThrow(this::providerNotVerified);
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
		eligibilityService.requireDevelopmentPolicy();
		FoodListing listing = listingRepository.findById(listingId).orElseThrow(this::listingNotFound);
		if (!listing.getProviderId().equals(providerId)) {
			throw listingNotFound();
		}
		if ((listing.getStatus() != FoodListingStatus.ACTIVE
				&& listing.getStatus() != FoodListingStatus.PARTIALLY_ALLOCATED)
				|| listing.getEligibilityStatus() != FoodEligibilityStatus.PROVISIONAL_ELIGIBLE
				|| !listing.getPickupDeadline().isAfter(clock.instant())
				|| listing.getQuantityRemaining().signum() <= 0) {
			throw new ApiException(HttpStatus.CONFLICT, "listing_not_matchable",
					"Only current, active, provisional-development listings with remaining stock can be matched.");
		}

		Page<FoodMatchCandidateProjection> candidates = requirementRepository.findCandidatesForListing(
				listingId, clock.instant(), PageRequest.of(page, size));
		return new FoodMatchCandidatePage(
				candidates.getContent().stream().map(this::response).toList(),
				candidates.getNumber(),
				candidates.getSize(),
				candidates.getTotalElements(),
				candidates.getTotalPages(),
				candidates.isLast());
	}

	private FoodMatchCandidate response(FoodMatchCandidateProjection candidate) {
		return new FoodMatchCandidate(
				candidate.getRecipientId(),
				candidate.getRequirementId(),
				candidate.getAnimalCategory(),
				candidate.getFoodRequirement(),
				candidate.getCapacityRemaining(),
				candidate.getCapacityUnit(),
				candidate.getDistanceKm());
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException forbidden() {
		return new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Food provider access is required.");
	}

	private ApiException providerNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "provider_not_verified",
				"A verified provider profile is required for matching.");
	}

	private ApiException listingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_listing_not_found", "The food listing was not found.");
	}
}
