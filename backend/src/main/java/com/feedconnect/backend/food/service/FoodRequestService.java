package com.feedconnect.backend.food.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.delivery.entity.DeliveryAssignment;
import com.feedconnect.backend.delivery.entity.DeliveryUtilization;
import com.feedconnect.backend.delivery.repository.DeliveryUtilizationRepository;
import com.feedconnect.backend.delivery.service.DeliveryAssignmentService;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodListingEventAction;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.food.domain.FoodRequestStatus;
import com.feedconnect.backend.food.dto.FoodRequestCreateRequest;
import com.feedconnect.backend.food.dto.FoodRequestDecisionRequest;
import com.feedconnect.backend.food.dto.FoodRequestPage;
import com.feedconnect.backend.food.dto.FoodRequestResponse;
import com.feedconnect.backend.food.entity.FoodAllocation;
import com.feedconnect.backend.food.entity.FoodAllocationEvent;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.entity.FoodListingEvent;
import com.feedconnect.backend.food.entity.FoodListingSuitability;
import com.feedconnect.backend.food.entity.FoodRequest;
import com.feedconnect.backend.food.entity.FoodRequestEvent;
import com.feedconnect.backend.food.repository.FoodAllocationEventRepository;
import com.feedconnect.backend.food.repository.FoodAllocationRepository;
import com.feedconnect.backend.food.repository.FoodListingEventRepository;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.food.repository.FoodRequestEventRepository;
import com.feedconnect.backend.food.repository.FoodRequestRepository;
import com.feedconnect.backend.notifications.domain.NotificationType;
import com.feedconnect.backend.notifications.service.NotificationService;
import com.feedconnect.backend.recipients.entity.RecipientRequirement;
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
public class FoodRequestService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<FoodRequestStatus> ACTIVE_REQUEST_STATUSES =
			Set.of(FoodRequestStatus.REQUESTED, FoodRequestStatus.ACCEPTED);

	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final RecipientRequirementRepository requirementRepository;
	private final FoodListingRepository listingRepository;
	private final FoodRequestRepository requestRepository;
	private final FoodRequestEventRepository requestEventRepository;
	private final FoodAllocationRepository allocationRepository;
	private final FoodAllocationEventRepository allocationEventRepository;
	private final FoodListingEventRepository listingEventRepository;
	private final FoodSafetyEligibilityService eligibilityService;
	private final DeliveryAssignmentService deliveryAssignmentService;
	private final DeliveryUtilizationRepository utilizationRepository;
	private final NotificationService notificationService;
	private final Clock clock;

	public FoodRequestService(
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			RecipientRequirementRepository requirementRepository,
			FoodListingRepository listingRepository,
			FoodRequestRepository requestRepository,
			FoodRequestEventRepository requestEventRepository,
			FoodAllocationRepository allocationRepository,
			FoodAllocationEventRepository allocationEventRepository,
			FoodListingEventRepository listingEventRepository,
			FoodSafetyEligibilityService eligibilityService,
			DeliveryAssignmentService deliveryAssignmentService,
			DeliveryUtilizationRepository utilizationRepository,
			NotificationService notificationService,
			Clock clock) {
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.requirementRepository = requirementRepository;
		this.listingRepository = listingRepository;
		this.requestRepository = requestRepository;
		this.requestEventRepository = requestEventRepository;
		this.allocationRepository = allocationRepository;
		this.allocationEventRepository = allocationEventRepository;
		this.listingEventRepository = listingEventRepository;
		this.eligibilityService = eligibilityService;
		this.deliveryAssignmentService = deliveryAssignmentService;
		this.utilizationRepository = utilizationRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public FoodRequestResponse createRequest(
			UUID recipientId,
			UUID listingId,
			FoodRequestCreateRequest request) {
		requireVerifiedRecipient(recipientId);
		eligibilityService.requireDevelopmentPolicy();
		FoodListing listing = listingRepository.findByIdForUpdate(listingId)
				.orElseThrow(this::listingNotFound);
		RecipientRequirement requirement = requirementRepository
				.findByIdForUpdate(request.requirementId())
				.filter(item -> item.getRecipientUserId().equals(recipientId) && item.isAvailable())
				.orElseThrow(this::requirementNotFound);
		validateListingForRequest(listing);
		requireVerifiedProvider(listing.getProviderId());
		validateRequirementMatch(listing, requirement);
		validateQuantity(
				request.quantity(),
				listing.getQuantityRemaining(),
				requirement,
				"Requested quantity exceeds available listing stock or recipient capacity.");
		if (requestRepository.existsByListingIdAndRecipientIdAndStatusIn(
				listingId, recipientId, ACTIVE_REQUEST_STATUSES)) {
			throw conflict("duplicate_food_request", "An active request already exists for this listing.");
		}

		Instant now = clock.instant();
		FoodRequest foodRequest = requestRepository.save(new FoodRequest(
				listingId,
				recipientId,
				requirement.getId(),
				request.quantity(),
				listing.getQuantityUnit(),
				now));
		requestEventRepository.save(new FoodRequestEvent(
				foodRequest, recipientId, "REQUESTED", null, FoodRequestStatus.REQUESTED, null, now));
		notificationService.create(
				listing.getProviderId(),
				NotificationType.FOOD_REQUEST_CREATED,
				"New food request",
				"A recipient requested food from one of your listings.",
				"FOOD_REQUEST",
				foodRequest.getId());
		return response(foodRequest);
	}

	@Transactional
	public FoodRequestResponse accept(UUID providerId, UUID requestId) {
		requireVerifiedProvider(providerId);
		UUID listingId = requestRepository.findListingIdById(requestId).orElseThrow(this::requestNotFound);
		FoodListing listing = listingRepository.findByIdForUpdate(listingId)
				.orElseThrow(this::listingNotFound);
		if (!listing.getProviderId().equals(providerId)) {
			throw requestNotFound();
		}
		RecipientRequirement requirement = requirementRepository
				.findByIdForUpdate(requestRepository.findRequirementIdById(requestId)
						.orElseThrow(this::requestNotFound))
				.orElseThrow(this::requirementNotFound);
		FoodRequest request = requestRepository.findByIdForUpdate(requestId)
				.orElseThrow(this::requestNotFound);

		if (request.getStatus() == FoodRequestStatus.ACCEPTED) {
			if (providerId.equals(request.getDecidedBy())) {
				return response(request);
			}
			throw conflict("invalid_request_transition", "Only the provider decision can be repeated.");
		}
		if (request.getStatus() != FoodRequestStatus.REQUESTED) {
			throw conflict("invalid_request_transition", "Only requested food can be accepted.");
		}
		validateListingForRequest(listing);
		validateRequirementForAcceptance(request.getRecipientId(), requirement);
		requireVerifiedRecipient(request.getRecipientId());
		validateRequirementMatch(listing, requirement);
		validateQuantity(
				request.getRequestedQuantity(),
				listing.getQuantityRemaining(),
				requirement,
				"Stock or recipient capacity is no longer sufficient.");

		Instant now = clock.instant();
		FoodListingStatus previousListingStatus = listing.getStatus();
		FoodAllocation allocation = allocationRepository.save(new FoodAllocation(
				request.getId(),
				listing.getId(),
				request.getRecipientId(),
				requirement.getId(),
				request.getRequestedQuantity(),
				now));
		deliveryAssignmentService.createForAllocation(allocation, providerId, now);
		request.accept(providerId, now);
		listing.reserve(request.getRequestedQuantity(), now);
		requestEventRepository.save(new FoodRequestEvent(
				request, providerId, "ACCEPTED", FoodRequestStatus.REQUESTED, request.getStatus(), null, now));
		allocationEventRepository.save(new FoodAllocationEvent(
				allocation,
				providerId,
				"RESERVED",
				null,
				FoodAllocationStatus.RESERVED,
				null,
				now));
		listingEventRepository.save(new FoodListingEvent(
				listing,
				providerId,
				FoodListingEventAction.ALLOCATION_RESERVED,
				previousListingStatus,
				listing.getStatus(),
				"Food request accepted.",
				now));
		notificationService.create(
				request.getRecipientId(),
				NotificationType.FOOD_REQUEST_ACCEPTED,
				"Food request accepted",
				"Your food request was accepted and the quantity was reserved.",
				"FOOD_REQUEST",
				request.getId());
		return response(request);
	}

	@Transactional
	public FoodRequestResponse reject(UUID providerId, UUID requestId, FoodRequestDecisionRequest decision) {
		requireVerifiedProvider(providerId);
		UUID listingId = requestRepository.findListingIdById(requestId).orElseThrow(this::requestNotFound);
		FoodListing listing = listingRepository.findByIdForUpdate(listingId)
				.orElseThrow(this::listingNotFound);
		if (!listing.getProviderId().equals(providerId)) {
			throw requestNotFound();
		}
		FoodRequest request = requestRepository.findByIdForUpdate(requestId)
				.orElseThrow(this::requestNotFound);
		String reason = normalize(decision.reason());
		if (request.getStatus() == FoodRequestStatus.REJECTED
				&& providerId.equals(request.getDecidedBy())
				&& reason.equals(request.getDecisionReason())) {
			return response(request);
		}
		if (request.getStatus() != FoodRequestStatus.REQUESTED) {
			throw conflict("invalid_request_transition", "Only requested food can be rejected.");
		}
		Instant now = clock.instant();
		request.reject(providerId, reason, now);
		requestEventRepository.save(new FoodRequestEvent(
				request, providerId, "REJECTED", FoodRequestStatus.REQUESTED, request.getStatus(), reason, now));
		notificationService.create(
				request.getRecipientId(),
				NotificationType.FOOD_REQUEST_REJECTED,
				"Food request declined",
				"The provider declined your food request.",
				"FOOD_REQUEST",
				request.getId());
		return response(request);
	}

	@Transactional
	public FoodRequestResponse cancel(UUID recipientId, UUID requestId) {
		requireActiveRecipient(recipientId);
		UUID listingId = requestRepository.findListingIdById(requestId).orElseThrow(this::requestNotFound);
		FoodListing listing = listingRepository.findByIdForUpdate(listingId)
				.orElseThrow(this::listingNotFound);
		if (!requestRepository.findRecipientIdById(requestId)
				.filter(recipientId::equals)
				.isPresent()) {
			throw requestNotFound();
		}
		RecipientRequirement requirement = requirementRepository
				.findByIdForUpdate(requestRepository.findRequirementIdById(requestId)
						.orElseThrow(this::requestNotFound))
				.orElseThrow(this::requirementNotFound);
		FoodRequest request = requestRepository.findByIdForUpdate(requestId)
				.orElseThrow(this::requestNotFound);
		if (request.getStatus() == FoodRequestStatus.CANCELLED
				&& recipientId.equals(request.getDecidedBy())) {
			return response(request);
		}
		if (request.getStatus() != FoodRequestStatus.REQUESTED
				&& request.getStatus() != FoodRequestStatus.ACCEPTED) {
			throw conflict("invalid_request_transition", "This food request cannot be cancelled.");
		}

		Instant now = clock.instant();
		if (request.getStatus() == FoodRequestStatus.REQUESTED) {
			request.cancel(recipientId, "Cancelled by recipient.", now);
			requestEventRepository.save(new FoodRequestEvent(
					request, recipientId, "CANCELLED", FoodRequestStatus.REQUESTED, request.getStatus(),
					request.getDecisionReason(), now));
			notifyProviderOfCancellation(listing, request);
			return response(request);
		}

		FoodAllocation allocation = allocationRepository.findByRequestId(requestId)
				.flatMap(item -> allocationRepository.findByIdForUpdate(item.getId()))
				.orElseThrow(this::allocationNotFound);
		if (allocation.getStatus() != FoodAllocationStatus.RESERVED) {
			throw conflict("invalid_allocation_transition", "The allocation is no longer reserved.");
		}
		if (!listing.getPickupDeadline().isAfter(now)
				|| listing.getStatus() == FoodListingStatus.EXPIRED
				|| listing.getStatus() == FoodListingStatus.WITHDRAWN) {
			throw conflict("listing_expired", "The pickup deadline has passed; expiration is being processed.");
		}

		deliveryAssignmentService.cancelForAllocation(
				allocation.getId(), recipientId, "Cancelled by recipient.", now);
		FoodListingStatus previousListingStatus = listing.getStatus();
		listing.release(allocation.getQuantityReserved(), now);
		allocation.cancel(now);
		request.cancel(recipientId, "Cancelled by recipient.", now);
		requestEventRepository.save(new FoodRequestEvent(
				request, recipientId, "CANCELLED", FoodRequestStatus.ACCEPTED, request.getStatus(),
				request.getDecisionReason(), now));
		allocationEventRepository.save(new FoodAllocationEvent(
				allocation,
				recipientId,
				"CANCELLED",
				FoodAllocationStatus.RESERVED,
				allocation.getStatus(),
				request.getDecisionReason(),
				now));
		listingEventRepository.save(new FoodListingEvent(
				listing,
				recipientId,
				FoodListingEventAction.ALLOCATION_RELEASED,
				previousListingStatus,
				listing.getStatus(),
				request.getDecisionReason(),
				now));
		notifyProviderOfCancellation(listing, request);
		return response(request);
	}

	private void notifyProviderOfCancellation(FoodListing listing, FoodRequest request) {
		notificationService.create(
				listing.getProviderId(),
				NotificationType.FOOD_REQUEST_CANCELLED,
				"Food request cancelled",
				"A recipient cancelled a request for one of your listings.",
				"FOOD_REQUEST",
				request.getId());
	}

	@Transactional(readOnly = true)
	public FoodRequestPage myRequests(UUID recipientId, int page, int size) {
		requireActiveRecipient(recipientId);
		validatePage(page, size);
		return page(requestRepository.findByRecipientIdOrderByCreatedAtDesc(
				recipientId, PageRequest.of(page, size)).map(this::response));
	}

	@Transactional(readOnly = true)
	public FoodRequestPage providerRequests(UUID providerId, int page, int size) {
		requireVerifiedProvider(providerId);
		validatePage(page, size);
		return page(requestRepository.findByProviderId(providerId, PageRequest.of(page, size))
				.map(this::response));
	}

	private void validateListingForRequest(FoodListing listing) {
		if ((listing.getStatus() != FoodListingStatus.ACTIVE
				&& listing.getStatus() != FoodListingStatus.PARTIALLY_ALLOCATED)
				|| listing.getEligibilityStatus() != FoodEligibilityStatus.PROVISIONAL_ELIGIBLE
				|| !listing.getPickupDeadline().isAfter(clock.instant())
				|| listing.getQuantityRemaining().signum() <= 0) {
			throw conflict("listing_unavailable", "This listing is expired or not accepting requests.");
		}
	}

	private void validateRequirementForAcceptance(UUID recipientId, RecipientRequirement requirement) {
		if (!requirement.getRecipientUserId().equals(recipientId) || !requirement.isAvailable()) {
			throw conflict("recipient_requirement_unavailable",
					"The recipient requirement is no longer available.");
		}
	}

	private void validateRequirementMatch(FoodListing listing, RecipientRequirement requirement) {
		boolean tagsMatch = listing.getSuitability().stream().anyMatch(tag ->
				tag.getAnimalCategory().equals(requirement.getAnimalCategory())
						&& tag.getFoodRequirement().equals(requirement.getFoodRequirement()));
		if (!tagsMatch || !listing.getQuantityUnit().equals(requirement.getCapacityUnit())) {
			throw conflict("requirement_mismatch", "The listing does not match this requirement and exact unit.");
		}
	}

	private void validateQuantity(
			BigDecimal quantity,
			BigDecimal listingRemaining,
			RecipientRequirement requirement,
			String message) {
		BigDecimal reserved = allocationRepository.sumReservedByRequirementId(requirement.getId());
		BigDecimal capacityRemaining = requirement.getCapacity().subtract(
				reserved == null ? BigDecimal.ZERO : reserved);
		if (quantity == null
				|| quantity.signum() <= 0
				|| quantity.compareTo(listingRemaining) > 0
				|| quantity.compareTo(capacityRemaining) > 0) {
			throw conflict("quantity_unavailable", message);
		}
	}

	private User requireVerifiedRecipient(UUID userId) {
		User user = requireActiveRecipient(userId);
		UserProfile profile = userProfileRepository.findById(userId).orElseThrow(this::recipientNotVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw recipientNotVerified();
		}
		return user;
	}

	private User requireActiveRecipient(UUID userId) {
		User user = userRepository.findById(userId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.ANIMAL_NGO && user.getRole() != UserRole.INDIVIDUAL_FEEDER) {
			throw forbidden();
		}
		return user;
	}

	private User requireVerifiedProvider(UUID userId) {
		User user = userRepository.findById(userId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.FOOD_PROVIDER) {
			throw forbidden();
		}
		UserProfile profile = userProfileRepository.findById(userId).orElseThrow(this::providerNotVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw providerNotVerified();
		}
		return user;
	}

	private FoodRequestResponse response(FoodRequest request) {
		var allocation = allocationRepository.findByRequestId(request.getId()).orElse(null);
		DeliveryAssignment assignment = allocation == null
				? null
				: deliveryAssignmentService.findByAllocation(allocation.getId()).orElse(null);
		DeliveryUtilization utilization = assignment == null
				? null
				: utilizationRepository.findByAssignmentId(assignment.getId()).orElse(null);
		return new FoodRequestResponse(
				request.getId(),
				request.getListingId(),
				request.getRecipientId(),
				request.getRequirementId(),
				request.getRequestedQuantity(),
				request.getQuantityUnit(),
				request.getStatus(),
				allocation == null ? null : allocation.getId(),
				allocation == null ? null : allocation.getStatus(),
				allocation == null ? null : allocation.getQuantityReserved(),
				assignment == null ? null : assignment.getId(),
				assignment == null ? null : assignment.getStatus(),
				assignment == null ? null : assignment.getQuantityDelivered(),
				utilization == null ? null : utilization.getStatus(),
				utilization == null ? null : utilization.getQuantityUtilized(),
				request.getCreatedAt(),
				request.getUpdatedAt());
	}

	private FoodRequestPage page(Page<FoodRequestResponse> result) {
		return new FoodRequestPage(
				result.getContent(),
				result.getNumber(),
				result.getSize(),
				result.getTotalElements(),
				result.getTotalPages(),
				result.isLast());
	}

	private void validatePage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
	}

	private String normalize(String value) {
		return value == null ? null : value.trim();
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException forbidden() {
		return new ApiException(HttpStatus.FORBIDDEN, "forbidden", "The authenticated role cannot perform this action.");
	}

	private ApiException recipientNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
				"A verified recipient profile is required for food requests.");
	}

	private ApiException providerNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "provider_not_verified",
				"A verified provider profile is required to manage food listings.");
	}

	private ApiException listingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_listing_not_found", "The food listing was not found.");
	}

	private ApiException requestNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_request_not_found", "The food request was not found.");
	}

	private ApiException requirementNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "recipient_requirement_not_found",
				"The requested recipient requirement was not found or is unavailable.");
	}

	private ApiException allocationNotFound() {
		return new ApiException(HttpStatus.CONFLICT, "food_allocation_not_found",
				"The accepted request has no active allocation.");
	}

	private ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}
}
