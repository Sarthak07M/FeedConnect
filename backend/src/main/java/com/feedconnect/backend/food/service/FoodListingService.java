package com.feedconnect.backend.food.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.delivery.service.DeliveryAssignmentService;
import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.domain.FoodListingEventAction;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.food.domain.FoodRequestStatus;
import com.feedconnect.backend.food.dto.FoodListingPage;
import com.feedconnect.backend.food.dto.FoodListingRequest;
import com.feedconnect.backend.food.dto.FoodListingResponse;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.entity.FoodListingEvent;
import com.feedconnect.backend.food.entity.FoodListingSuitability;
import com.feedconnect.backend.food.entity.FoodAllocation;
import com.feedconnect.backend.food.entity.FoodAllocationEvent;
import com.feedconnect.backend.food.entity.FoodRequest;
import com.feedconnect.backend.food.entity.FoodRequestEvent;
import com.feedconnect.backend.food.repository.FoodAllocationEventRepository;
import com.feedconnect.backend.food.repository.FoodAllocationRepository;
import com.feedconnect.backend.food.repository.FoodListingEventRepository;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.food.repository.FoodRequestEventRepository;
import com.feedconnect.backend.food.repository.FoodRequestRepository;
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
public class FoodListingService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final int EXPIRATION_BATCH_SIZE = 100;

	private final FoodListingRepository listingRepository;
	private final FoodListingEventRepository eventRepository;
	private final FoodRequestRepository requestRepository;
	private final FoodRequestEventRepository requestEventRepository;
	private final FoodAllocationRepository allocationRepository;
	private final FoodAllocationEventRepository allocationEventRepository;
	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final FoodSafetyEligibilityService eligibilityService;
	private final DeliveryAssignmentService deliveryAssignmentService;
	private final Clock clock;

	public FoodListingService(
			FoodListingRepository listingRepository,
			FoodListingEventRepository eventRepository,
			FoodRequestRepository requestRepository,
			FoodRequestEventRepository requestEventRepository,
			FoodAllocationRepository allocationRepository,
			FoodAllocationEventRepository allocationEventRepository,
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			FoodSafetyEligibilityService eligibilityService,
			DeliveryAssignmentService deliveryAssignmentService,
			Clock clock) {
		this.listingRepository = listingRepository;
		this.eventRepository = eventRepository;
		this.requestRepository = requestRepository;
		this.requestEventRepository = requestEventRepository;
		this.allocationRepository = allocationRepository;
		this.allocationEventRepository = allocationEventRepository;
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.eligibilityService = eligibilityService;
		this.deliveryAssignmentService = deliveryAssignmentService;
		this.clock = clock;
	}

	@Transactional
	public FoodListingResponse create(UUID providerId, FoodListingRequest request) {
		User provider = requireVerifiedProvider(providerId);
		validateTimes(request);
		UserProfile profile = requirePickupLocation(providerId);
		Instant now = clock.instant();
		FoodListing listing = new FoodListing(provider, now);
		listing.updateDetails(
				normalize(request.title()),
				normalize(request.description()),
				normalize(request.ingredients()),
				request.quantity(),
				normalizeUnit(request.quantityUnit()),
				request.preparedAt(),
				normalize(request.storageConditions()),
				request.pickupDeadline(),
				pickupAddress(profile),
				profile.getCity(),
				profile.getLatitude(),
				profile.getLongitude(),
				request.ingredientsDisclosed(),
				request.storageDetailsDisclosed(),
				eligibilityService.evaluate(request),
				suitability(listing, request),
				now);
		listing = listingRepository.save(listing);
		eventRepository.save(new FoodListingEvent(
				listing, providerId, FoodListingEventAction.CREATED, null, listing.getStatus(), null, now));
		return response(listing);
	}

	@Transactional
	public FoodListingResponse update(UUID providerId, UUID listingId, FoodListingRequest request) {
		User provider = requireVerifiedProvider(providerId);
		FoodListing listing = findOwnedListingForUpdate(provider, listingId);
		if (listing.getStatus() != FoodListingStatus.DRAFT) {
			throw conflict("listing_not_editable", "Only draft listings can be edited.");
		}
		validateTimes(request);
		Instant now = clock.instant();
		FoodListingStatus previous = listing.getStatus();
		UserProfile profile = requirePickupLocation(providerId);
		listing.updateDetails(
				normalize(request.title()),
				normalize(request.description()),
				normalize(request.ingredients()),
				request.quantity(),
				normalizeUnit(request.quantityUnit()),
				request.preparedAt(),
				normalize(request.storageConditions()),
				request.pickupDeadline(),
				pickupAddress(profile),
				profile.getCity(),
				profile.getLatitude(),
				profile.getLongitude(),
				request.ingredientsDisclosed(),
				request.storageDetailsDisclosed(),
				eligibilityService.evaluate(request),
				suitability(listing, request),
				now);
		eventRepository.save(new FoodListingEvent(
				listing, providerId, FoodListingEventAction.UPDATED, previous, listing.getStatus(), null, now));
		return response(listing);
	}

	@Transactional(readOnly = true)
	public FoodListingPage myListings(UUID providerId, int page, int size) {
		requireActiveProvider(providerId);
		validatePage(page, size);
		Page<FoodListingResponse> results = listingRepository
				.findByProvider_IdOrderByCreatedAtDesc(providerId, PageRequest.of(page, size))
				.map(this::response);
		return page(results);
	}

	@Transactional(readOnly = true)
	public FoodListingResponse getMine(UUID providerId, UUID listingId) {
		requireActiveProvider(providerId);
		FoodListing listing = listingRepository.findById(listingId).orElseThrow(this::listingNotFound);
		if (!listing.getProviderId().equals(providerId)) {
			throw listingNotFound();
		}
		return response(listing);
	}

	@Transactional
	public FoodListingResponse publish(UUID providerId, UUID listingId) {
		User provider = requireVerifiedProvider(providerId);
		eligibilityService.requireDevelopmentPolicy();
		FoodListing listing = findOwnedListingForUpdate(provider, listingId);
		if (listing.getStatus() != FoodListingStatus.DRAFT) {
			throw conflict("invalid_listing_transition", "Only draft listings can be published.");
		}
		if (!listing.getPickupDeadline().isAfter(clock.instant())) {
			throw conflict("listing_deadline_passed", "The pickup deadline must be in the future.");
		}
		if (listing.getEligibilityStatus() != FoodEligibilityStatus.PROVISIONAL_ELIGIBLE) {
			throw conflict("listing_not_eligible", "Required safety declarations are incomplete.");
		}

		Instant now = clock.instant();
		listing.publish(now);
		eventRepository.save(new FoodListingEvent(
				listing,
				providerId,
				FoodListingEventAction.PUBLISHED,
				FoodListingStatus.DRAFT,
				listing.getStatus(),
				"Development-only provisional eligibility; not a safety approval.",
				now));
		return response(listing);
	}

	@Transactional
	public FoodListingResponse withdraw(UUID providerId, UUID listingId) {
		User provider = requireActiveProvider(providerId);
		FoodListing listing = findOwnedListingForUpdate(provider, listingId);
		if (listing.getStatus() != FoodListingStatus.DRAFT
				&& listing.getStatus() != FoodListingStatus.ACTIVE
				&& listing.getStatus() != FoodListingStatus.PARTIALLY_ALLOCATED) {
			throw conflict("invalid_listing_transition", "This listing cannot be withdrawn.");
		}
		if (allocationRepository.existsByListingIdAndStatusIn(
				listingId, java.util.Set.of(FoodAllocationStatus.RESERVED))) {
			throw conflict("active_allocation_exists",
					"Cancel active allocations before withdrawing this listing.");
		}
		Instant now = clock.instant();
		FoodListingStatus previous = listing.getStatus();
		for (FoodRequest request : requestRepository.findByListingIdAndStatusInForUpdate(
				listingId, java.util.Set.of(FoodRequestStatus.REQUESTED))) {
			request.reject(providerId, "Listing withdrawn by provider.", now);
			requestEventRepository.save(new FoodRequestEvent(
					request,
					providerId,
					"REJECTED",
					FoodRequestStatus.REQUESTED,
					request.getStatus(),
					request.getDecisionReason(),
					now));
		}
		listing.withdraw(now);
		eventRepository.save(new FoodListingEvent(
				listing, providerId, FoodListingEventAction.WITHDRAWN, previous, listing.getStatus(), null, now));
		return response(listing);
	}

	@Transactional
	public int expireDueListings() {
		Instant now = clock.instant();
		List<FoodListing> dueListings = listingRepository.findDueForExpiration(
				now,
				java.util.Set.of(
						FoodListingStatus.ACTIVE,
						FoodListingStatus.PARTIALLY_ALLOCATED,
						FoodListingStatus.ALLOCATED),
				PageRequest.of(0, EXPIRATION_BATCH_SIZE));
		for (FoodListing listing : dueListings) {
			FoodListingStatus previous = listing.getStatus();
			listing.expire(now);
			for (FoodRequest request : requestRepository.findByListingIdAndStatusInForUpdate(
					listing.getId(), java.util.Set.of(FoodRequestStatus.REQUESTED, FoodRequestStatus.ACCEPTED))) {
				if (request.getStatus() == FoodRequestStatus.ACCEPTED) {
					FoodAllocation allocation = allocationRepository.findByRequestId(request.getId())
							.flatMap(item -> allocationRepository.findByIdForUpdate(item.getId()))
							.orElseThrow(() -> new IllegalStateException(
									"An accepted food request must have an allocation."));
					if (deliveryAssignmentService.isInCustodyOrDelivered(allocation.getId())) {
						continue;
					}
					if (allocation.getStatus() == FoodAllocationStatus.RESERVED) {
						allocation.expire(now);
						allocationEventRepository.save(new FoodAllocationEvent(
								allocation,
								null,
								"EXPIRED",
								FoodAllocationStatus.RESERVED,
								FoodAllocationStatus.EXPIRED,
								"Pickup deadline passed.",
								now));
						deliveryAssignmentService.cancelForAllocation(
								allocation.getId(), null, "Pickup deadline passed.", now);
					}
				}
				FoodRequestStatus previousRequestStatus = request.getStatus();
				request.expire(now);
				requestEventRepository.save(new FoodRequestEvent(
						request,
						null,
						"EXPIRED",
						previousRequestStatus,
						request.getStatus(),
						request.getDecisionReason(),
						now));
			}
			eventRepository.save(new FoodListingEvent(
					listing, null, FoodListingEventAction.EXPIRED, previous, listing.getStatus(), null, now));
		}
		return dueListings.size();
	}

	private User requireVerifiedProvider(UUID providerId) {
		User provider = requireActiveProvider(providerId);
		UserProfile profile = userProfileRepository.findById(providerId).orElseThrow(this::profileNotVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw profileNotVerified();
		}
		return provider;
	}

	private User requireActiveProvider(UUID providerId) {
		User provider = userRepository.findById(providerId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (provider.getRole() != UserRole.FOOD_PROVIDER) {
			throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Food provider access is required.");
		}
		return provider;
	}

	private UserProfile requirePickupLocation(UUID providerId) {
		UserProfile profile = userProfileRepository.findById(providerId).orElseThrow(this::profileNotVerified);
		if (profile.getLatitude() == null || profile.getLongitude() == null || isBlank(profile.getCity())) {
			throw conflict("pickup_location_required", "A verified provider profile with coordinates and city is required.");
		}
		return profile;
	}

	private FoodListing findOwnedListingForUpdate(User provider, UUID listingId) {
		FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElseThrow(this::listingNotFound);
		if (!listing.getProviderId().equals(provider.getId())) {
			throw listingNotFound();
		}
		return listing;
	}

	private List<FoodListingSuitability> suitability(FoodListing listing, FoodListingRequest request) {
		List<FoodListingSuitability> result = new ArrayList<>();
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (FoodListingRequest.SuitabilityTagRequest item : request.suitability()) {
			String animalCategory = normalizeTag(item.animalCategory());
			String foodRequirement = normalizeTag(item.foodRequirement());
			String uniqueKey = animalCategory + "\u0000" + foodRequirement;
			if (!seen.add(uniqueKey)) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "duplicate_suitability_tag",
						"Suitability tags must be unique.");
			}
			result.add(new FoodListingSuitability(listing, animalCategory, foodRequirement));
		}
		return result;
	}

	private FoodListingResponse response(FoodListing listing) {
		return new FoodListingResponse(
				listing.getId(),
				listing.getProviderId(),
				listing.getTitle(),
				listing.getDescription(),
				listing.getIngredients(),
				listing.getQuantityTotal(),
				listing.getQuantityRemaining(),
				listing.getQuantityUnit(),
				listing.getPreparedAt(),
				listing.getStorageConditions(),
				listing.getPickupDeadline(),
				listing.getPickupAddress(),
				listing.getPickupCity(),
				listing.getPickupLatitude(),
				listing.getPickupLongitude(),
				listing.isIngredientsDisclosed(),
				listing.isStorageDetailsDisclosed(),
				listing.getStatus(),
				listing.getEligibilityStatus(),
				listing.getSuitability().stream()
						.map(tag -> new FoodListingResponse.SuitabilityTag(
								tag.getAnimalCategory(), tag.getFoodRequirement()))
						.toList(),
				listing.getCreatedAt(),
				listing.getUpdatedAt());
	}

	private FoodListingPage page(Page<FoodListingResponse> result) {
		return new FoodListingPage(
				result.getContent(),
				result.getNumber(),
				result.getSize(),
				result.getTotalElements(),
				result.getTotalPages(),
				result.isLast());
	}

	private void validateTimes(FoodListingRequest request) {
		if (!request.preparedAt().isBefore(request.pickupDeadline())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_listing_times",
					"Preparation time must be before the pickup deadline.");
		}
	}

	private void validatePage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
	}

	private String pickupAddress(UserProfile profile) {
		return java.util.stream.Stream.of(
						profile.getAddressLine1(),
						profile.getAddressLine2(),
						profile.getCity(),
						profile.getRegion(),
						profile.getPostalCode(),
						profile.getCountryCode())
				.filter(value -> !isBlank(value))
				.map(String::trim)
				.collect(java.util.stream.Collectors.joining(", "));
	}

	private String normalizeTag(String value) {
		return normalize(value).toLowerCase(Locale.ROOT);
	}

	private String normalizeUnit(String value) {
		return normalize(value).toLowerCase(Locale.ROOT);
	}

	private String normalize(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private ApiException listingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_listing_not_found", "The food listing was not found.");
	}

	private ApiException profileNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "provider_not_verified",
				"A verified provider profile is required for food listings.");
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}
}
