package com.feedconnect.backend.delivery.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.Optional;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.delivery.domain.OtpPurpose;
import com.feedconnect.backend.delivery.dto.DeliveryConfirmationRequest;
import com.feedconnect.backend.delivery.dto.DeliveryAssignmentPage;
import com.feedconnect.backend.delivery.dto.DeliveryAssignmentResponse;
import com.feedconnect.backend.delivery.dto.DeliveryAvailabilityResponse;
import com.feedconnect.backend.delivery.dto.OtpChallengeResponse;
import com.feedconnect.backend.delivery.entity.DeliveryAssignment;
import com.feedconnect.backend.delivery.entity.DeliveryAssignmentEvent;
import com.feedconnect.backend.delivery.entity.DeliveryPartnerAvailability;
import com.feedconnect.backend.food.entity.FoodAllocationEvent;
import com.feedconnect.backend.delivery.repository.DeliveryAssignmentEventRepository;
import com.feedconnect.backend.delivery.repository.DeliveryAssignmentRepository;
import com.feedconnect.backend.delivery.repository.DeliveryPartnerAvailabilityRepository;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.food.entity.FoodAllocation;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.repository.FoodAllocationRepository;
import com.feedconnect.backend.food.repository.FoodAllocationEventRepository;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.notifications.domain.NotificationType;
import com.feedconnect.backend.notifications.service.NotificationService;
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
public class DeliveryAssignmentService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<DeliveryAssignmentStatus> PARTNER_BUSY_STATUSES =
			Set.of(DeliveryAssignmentStatus.ASSIGNED, DeliveryAssignmentStatus.PICKED_UP);

	private final DeliveryAssignmentRepository assignmentRepository;
	private final DeliveryAssignmentEventRepository eventRepository;
	private final DeliveryPartnerAvailabilityRepository availabilityRepository;
	private final FoodAllocationRepository allocationRepository;
	private final FoodAllocationEventRepository allocationEventRepository;
	private final FoodListingRepository listingRepository;
	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final OtpChallengeService otpChallengeService;
	private final NotificationService notificationService;
	private final Clock clock;

	public DeliveryAssignmentService(
			DeliveryAssignmentRepository assignmentRepository,
			DeliveryAssignmentEventRepository eventRepository,
			DeliveryPartnerAvailabilityRepository availabilityRepository,
			FoodAllocationRepository allocationRepository,
			FoodAllocationEventRepository allocationEventRepository,
			FoodListingRepository listingRepository,
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			OtpChallengeService otpChallengeService,
			NotificationService notificationService,
			Clock clock) {
		this.assignmentRepository = assignmentRepository;
		this.eventRepository = eventRepository;
		this.availabilityRepository = availabilityRepository;
		this.allocationRepository = allocationRepository;
		this.allocationEventRepository = allocationEventRepository;
		this.listingRepository = listingRepository;
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.otpChallengeService = otpChallengeService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public DeliveryAssignment createForAllocation(FoodAllocation allocation, UUID providerId, Instant now) {
		DeliveryAssignment assignment = assignmentRepository.save(new DeliveryAssignment(allocation, now));
		eventRepository.save(new DeliveryAssignmentEvent(
				assignment, providerId, "CREATED", null, DeliveryAssignmentStatus.OPEN, null, now));
		FoodListing listing = listingRepository.findById(allocation.getListingId())
				.orElseThrow(this::listingNotFound);
		String pickupArea = listing.getPickupCity() == null ? "the listed pickup area" : listing.getPickupCity();
		for (UUID partnerId : availabilityRepository.findActiveVerifiedAvailablePartnerIds()) {
			notificationService.create(
					partnerId,
					NotificationType.DELIVERY_ASSIGNMENT_AVAILABLE,
					"Delivery assignment available",
					"A pickup assignment is available in " + pickupArea + ".",
					"DELIVERY_ASSIGNMENT",
					assignment.getId());
		}
		return assignment;
	}

	@Transactional(readOnly = true)
	public Optional<DeliveryAssignment> findByAllocation(UUID allocationId) {
		return assignmentRepository.findByAllocation_Id(allocationId);
	}

	@Transactional(readOnly = true)
	public boolean isInCustodyOrDelivered(UUID allocationId) {
		return assignmentRepository.findByAllocation_Id(allocationId)
				.map(assignment -> assignment.getPickedUpAt() != null
						|| assignment.getStatus() == DeliveryAssignmentStatus.PICKED_UP
						|| assignment.getStatus() == DeliveryAssignmentStatus.DELIVERED)
				.orElse(false);
	}

	@Transactional
	public DeliveryAvailabilityResponse updateAvailability(UUID partnerId, boolean available) {
		requireVerifiedPartner(partnerId);
		ensureAvailabilityRow(partnerId);
		DeliveryPartnerAvailability state = availabilityRepository.findByPartnerIdForUpdate(partnerId)
				.orElseThrow(() -> new IllegalStateException("Partner availability row was not created."));
		if (available && assignmentRepository.existsByPartnerIdAndStatusIn(partnerId, PARTNER_BUSY_STATUSES)) {
			throw conflict("partner_has_active_assignment",
					"Availability cannot be enabled while an assignment is active.");
		}
		Instant now = clock.instant();
		boolean wasAvailable = state.isAvailable();
		state.setAvailable(available, now);
		if (available && !wasAvailable
				&& !assignmentRepository.findOpenAssignments(now, PageRequest.of(0, 1)).isEmpty()) {
			notificationService.create(
					partnerId,
					NotificationType.DELIVERY_ASSIGNMENT_AVAILABLE,
					"Delivery assignments available",
					"Open delivery assignments are available to review.",
					null,
					null);
		}
		return availabilityResponse(state);
	}

	@Transactional(readOnly = true)
	public DeliveryAvailabilityResponse myAvailability(UUID partnerId) {
		requireActivePartner(partnerId);
		return availabilityRepository.findById(partnerId)
				.map(this::availabilityResponse)
				.orElseGet(() -> new DeliveryAvailabilityResponse(partnerId, false, null));
	}

	@Transactional(readOnly = true)
	public DeliveryAssignmentPage availableAssignments(UUID partnerId, int page, int size) {
		requireVerifiedPartner(partnerId);
		validatePage(page, size);
		DeliveryPartnerAvailability state = availabilityRepository.findById(partnerId)
				.orElseThrow(() -> conflict("partner_unavailable", "Set availability before viewing assignments."));
		if (!state.isAvailable()) {
			throw conflict("partner_unavailable", "Set availability before viewing assignments.");
		}
		return page(assignmentRepository.findOpenAssignments(
				clock.instant(), PageRequest.of(page, size)), partnerId);
	}

	@Transactional(readOnly = true)
	public DeliveryAssignmentPage myAssignments(UUID partnerId, int page, int size) {
		requireVerifiedPartner(partnerId);
		validatePage(page, size);
		return page(assignmentRepository.findByPartnerIdOrderByUpdatedAtDesc(
				partnerId, PageRequest.of(page, size)), partnerId);
	}

	@Transactional(readOnly = true)
	public DeliveryAssignmentPage adminAssignments(
			UUID adminId,
			int page,
			int size,
			DeliveryAssignmentStatus status,
			String search) {
		requireAdmin(adminId);
		validatePage(page, size);
		String normalized = normalizeAdminSearch(search);
		String searchPrefix = normalized.isEmpty() ? "" : normalized + "%";
		return page(assignmentRepository.findAllForAdmin(
				status == null ? "" : status.name(),
				normalized,
				searchPrefix,
				PageRequest.of(page, size)), adminId);
	}

	@Transactional
	public DeliveryAssignmentResponse accept(UUID partnerId, UUID assignmentId) {
		requireVerifiedPartner(partnerId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		FoodListing listing = context.listing();
		FoodAllocation allocation = context.allocation();
		if (assignment.getStatus() == DeliveryAssignmentStatus.ASSIGNED
				&& partnerId.equals(assignment.getPartnerId())) {
			return response(assignment, partnerId);
		}
		requireOpenAllocation(listing, allocation);
		if (assignment.getStatus() != DeliveryAssignmentStatus.OPEN) {
			throw conflict("invalid_assignment_transition", "Only an open assignment can be accepted.");
		}
		DeliveryPartnerAvailability state = availabilityRepository.findByPartnerIdForUpdate(partnerId)
				.orElseThrow(() -> conflict("partner_unavailable", "Set availability before accepting an assignment."));
		if (!state.isAvailable()) {
			throw conflict("partner_unavailable", "The delivery partner is not available.");
		}

		Instant now = clock.instant();
		assignment.assign(partnerId, now);
		state.setAvailable(false, now);
		record(assignment, partnerId, "ACCEPTED", DeliveryAssignmentStatus.OPEN, null, now);
		notifyAssignmentParties(
				assignment,
				listing,
				NotificationType.DELIVERY_ASSIGNMENT_ACCEPTED,
				"A delivery partner accepted the assignment.");
		return response(assignment, partnerId);
	}

	@Transactional
	public DeliveryAssignmentResponse reject(
			UUID partnerId, UUID assignmentId, String reason) {
		requireVerifiedPartner(partnerId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		requireOpenAllocation(context.listing(), context.allocation());
		requireAssignedPartner(assignment, partnerId);
		if (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED) {
			throw conflict("invalid_assignment_transition", "Only an assignment awaiting pickup can be rejected.");
		}
		Instant now = clock.instant();
		DeliveryAssignmentStatus previous = assignment.getStatus();
		assignment.reject(now);
		setPartnerAvailable(partnerId, true, now);
		record(assignment, partnerId, "REJECTED", previous, normalize(reason), now);
		notifyAssignmentParties(
				assignment,
				context.listing(),
				NotificationType.DELIVERY_ASSIGNMENT_REJECTED,
				"The assigned partner released the delivery.");
		return response(assignment, partnerId);
	}

	@Transactional
	public OtpChallengeResponse issuePickupOtp(UUID providerId, UUID assignmentId) {
		AssignmentContext context = findForUpdate(assignmentId);
		requireVerifiedProvider(providerId);
		if (!providerId.equals(context.listing().getProviderId())) {
			throw assignmentNotFound();
		}
		if (context.assignment().getStatus() != DeliveryAssignmentStatus.ASSIGNED) {
			throw conflict("invalid_assignment_transition", "Pickup verification is available only for an assigned delivery.");
		}
		return otpChallengeService.issue(assignmentId, OtpPurpose.PICKUP, providerId);
	}

	@Transactional
	public OtpChallengeResponse issueDeliveryOtp(UUID recipientId, UUID assignmentId) {
		AssignmentContext context = findForUpdate(assignmentId);
		requireVerifiedRecipient(recipientId);
		if (!recipientId.equals(context.allocation().getRecipientId())) {
			throw assignmentNotFound();
		}
		if (context.assignment().getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
			throw conflict("invalid_assignment_transition",
					"Delivery verification is available only after pickup is recorded.");
		}
		return otpChallengeService.issue(assignmentId, OtpPurpose.DELIVERY, recipientId);
	}

	@Transactional(noRollbackFor = ApiException.class)
	public DeliveryAssignmentResponse markPickedUp(UUID partnerId, UUID assignmentId, String code) {
		requireVerifiedPartner(partnerId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		FoodListing listing = context.listing();
		FoodAllocation allocation = context.allocation();
		requireAssignedPartner(assignment, partnerId);
		requireOpenAllocation(listing, allocation);
		if (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED) {
			throw conflict("invalid_assignment_transition", "Only an assigned delivery can be picked up.");
		}
		Instant now = clock.instant();
		otpChallengeService.verify(assignmentId, OtpPurpose.PICKUP, partnerId, code);
		DeliveryAssignmentStatus previous = assignment.getStatus();
		assignment.markPickedUp(now);
		record(assignment, partnerId, "PICKED_UP", previous, null, now);
		notifyAssignmentParties(
				assignment,
				listing,
				NotificationType.DELIVERY_PICKED_UP,
				"Pickup was verified; the delivery is underway.");
		return response(assignment, partnerId);
	}

	@Transactional(noRollbackFor = ApiException.class)
	public DeliveryAssignmentResponse markDelivered(
			UUID partnerId, UUID assignmentId, DeliveryConfirmationRequest request) {
		requireVerifiedPartner(partnerId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		FoodListing listing = context.listing();
		FoodAllocation allocation = context.allocation();
		requireAssignedPartner(assignment, partnerId);
		requireReservedAllocation(allocation);
		if (assignment.getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
			throw conflict("invalid_assignment_transition", "Pickup must be recorded before delivery.");
		}
		if (request.quantityDelivered().compareTo(allocation.getQuantityReserved()) > 0) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_delivery_quantity",
					"Delivered quantity cannot exceed the reserved quantity.");
		}
		Instant now = clock.instant();
		otpChallengeService.verify(assignmentId, OtpPurpose.DELIVERY, partnerId, request.code());
		DeliveryAssignmentStatus previous = assignment.getStatus();
		assignment.markDelivered(
				allocation.getRecipientId(),
				request.quantityDelivered(),
				normalize(request.notes()),
				now);
		allocation.delivered(now);
		allocationEventRepository.save(new FoodAllocationEvent(
				allocation,
				partnerId,
				"DELIVERED",
				FoodAllocationStatus.RESERVED,
				FoodAllocationStatus.DELIVERED,
				null,
				now));
		setPartnerAvailable(partnerId, true, now);
		record(assignment, partnerId, "DELIVERED", previous, null, now);
		notifyAssignmentParties(
				assignment,
				listing,
				NotificationType.DELIVERY_COMPLETED,
				"Delivery was verified. The recipient can now report utilization.");
		return response(assignment, partnerId);
	}

	@Transactional
	public DeliveryAssignmentResponse markFailed(UUID partnerId, UUID assignmentId, String reason) {
		requireVerifiedPartner(partnerId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		requireAssignedPartner(assignment, partnerId);
		if (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED
				&& assignment.getStatus() != DeliveryAssignmentStatus.PICKED_UP) {
			throw conflict("invalid_assignment_transition", "Only an active delivery can be marked failed.");
		}
		Instant now = clock.instant();
		DeliveryAssignmentStatus previous = assignment.getStatus();
		assignment.markFailed(now);
		setPartnerAvailable(partnerId, true, now);
		record(assignment, partnerId, "FAILED", previous, normalize(reason), now);
		notifyAssignmentParties(
				assignment,
				context.listing(),
				NotificationType.DELIVERY_FAILED,
				"Delivery requires follow-up.");
		return response(assignment, partnerId);
	}

	@Transactional
	public DeliveryAssignmentResponse reassign(UUID adminId, UUID assignmentId, String reason) {
		requireAdmin(adminId);
		AssignmentContext context = findForUpdate(assignmentId);
		DeliveryAssignment assignment = context.assignment();
		FoodListing listing = context.listing();
		FoodAllocation allocation = context.allocation();
		if (assignment.getPickedUpAt() != null
				|| (assignment.getStatus() != DeliveryAssignmentStatus.ASSIGNED
						&& assignment.getStatus() != DeliveryAssignmentStatus.REJECTED
						&& assignment.getStatus() != DeliveryAssignmentStatus.FAILED)) {
			throw conflict("invalid_assignment_transition",
					"Only an assignment not yet picked up can be reassigned.");
		}
		requireOpenAllocation(listing, allocation);
		Instant now = clock.instant();
		DeliveryAssignmentStatus previous = assignment.getStatus();
		UUID previousPartner = assignment.getPartnerId();
		if (previousPartner != null) {
			setPartnerAvailable(previousPartner, true, now);
		}
		assignment.reassign(now);
		record(assignment, adminId, "REASSIGNED", previous, normalize(reason), now);
		notificationService.create(
				listing.getProviderId(),
				NotificationType.DELIVERY_REASSIGNED,
				"Delivery assignment reopened",
				"An administrator returned the delivery to the open assignment queue.",
				"DELIVERY_ASSIGNMENT",
				assignmentId);
		if (previousPartner != null) {
			notificationService.create(
					previousPartner,
					NotificationType.DELIVERY_REASSIGNED,
					"Delivery assignment reassigned",
					"An administrator reassigned this delivery before pickup.",
					"DELIVERY_ASSIGNMENT",
					assignmentId);
		}
		notifyAvailablePartners(assignment, listing);
		return response(assignment, adminId);
	}

	@Transactional
	public void cancelForAllocation(UUID allocationId, UUID actorId, String reason, Instant now) {
		DeliveryAssignment assignment = assignmentRepository.findByAllocationIdForUpdate(allocationId)
				.orElseThrow(() -> conflict(
						"delivery_assignment_not_found", "The reserved allocation has no delivery assignment."));
		if (assignment.getStatus() == DeliveryAssignmentStatus.CANCELLED) {
			return;
		}
		if (assignment.getStatus() == DeliveryAssignmentStatus.PICKED_UP
				|| assignment.getStatus() == DeliveryAssignmentStatus.DELIVERED
				|| assignment.getPickedUpAt() != null) {
			throw conflict("delivery_already_started", "Food cannot be cancelled after pickup.");
		}
		DeliveryAssignmentStatus previous = assignment.getStatus();
		FoodListing listing = listingRepository.findById(assignment.getAllocation().getListingId())
				.orElseThrow(this::listingNotFound);
		UUID previousPartner = assignment.getPartnerId();
		if (assignment.getPartnerId() != null) {
			setPartnerAvailable(assignment.getPartnerId(), true, now);
		}
		assignment.cancel(now);
		record(assignment, actorId, "CANCELLED", previous, normalize(reason), now);
		notificationService.create(
				listing.getProviderId(),
				NotificationType.DELIVERY_CANCELLED,
				"Delivery assignment cancelled",
				"A reserved delivery was cancelled by the recipient.",
				"DELIVERY_ASSIGNMENT",
				assignment.getId());
		if (previousPartner != null) {
			notificationService.create(
					previousPartner,
					NotificationType.DELIVERY_CANCELLED,
					"Delivery assignment cancelled",
					"A delivery you accepted was cancelled before pickup.",
					"DELIVERY_ASSIGNMENT",
					assignment.getId());
		}
	}

	private void notifyAssignmentParties(
			DeliveryAssignment assignment,
			FoodListing listing,
			NotificationType type,
			String message) {
		notificationService.create(
				listing.getProviderId(),
				type,
				"Delivery status updated",
				message,
				"DELIVERY_ASSIGNMENT",
				assignment.getId());
		notificationService.create(
				assignment.getAllocation().getRecipientId(),
				type,
				"Delivery status updated",
				message,
				"DELIVERY_ASSIGNMENT",
				assignment.getId());
	}

	private void notifyAvailablePartners(DeliveryAssignment assignment, FoodListing listing) {
		String pickupArea = listing.getPickupCity() == null ? "the listed pickup area" : listing.getPickupCity();
		for (UUID partnerId : availabilityRepository.findActiveVerifiedAvailablePartnerIds()) {
			notificationService.create(
					partnerId,
					NotificationType.DELIVERY_ASSIGNMENT_AVAILABLE,
					"Delivery assignment available",
					"A pickup assignment is available in " + pickupArea + ".",
					"DELIVERY_ASSIGNMENT",
					assignment.getId());
		}
	}

	private AssignmentContext findForUpdate(UUID assignmentId) {
		UUID listingId = assignmentRepository.findListingIdById(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElseThrow(this::listingNotFound);
		UUID allocationId = assignmentRepository.findAllocationIdById(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		FoodAllocation allocation = allocationRepository.findByIdForUpdate(allocationId)
				.orElseThrow(() -> conflict("food_allocation_not_found", "The allocation was not found."));
		DeliveryAssignment assignment = assignmentRepository.findByIdForUpdate(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		return new AssignmentContext(assignment, listing, allocation);
	}

	private void requireOpenAllocation(FoodListing listing, FoodAllocation allocation) {
		if (!listing.getPickupDeadline().isAfter(clock.instant())
				|| listing.getStatus() == FoodListingStatus.EXPIRED
				|| listing.getStatus() == FoodListingStatus.WITHDRAWN) {
			throw conflict("allocation_unavailable", "The allocation is no longer available for delivery.");
		}
		requireReservedAllocation(allocation);
	}

	private void requireReservedAllocation(FoodAllocation allocation) {
		if (allocation.getStatus() != FoodAllocationStatus.RESERVED) {
			throw conflict("allocation_unavailable", "The allocation is no longer available for delivery.");
		}
	}

	private void requireAssignedPartner(DeliveryAssignment assignment, UUID partnerId) {
		if (!partnerId.equals(assignment.getPartnerId())) {
			throw assignmentNotFound();
		}
	}

	private void setPartnerAvailable(UUID partnerId, boolean available, Instant now) {
		DeliveryPartnerAvailability state = availabilityRepository.findByPartnerIdForUpdate(partnerId)
				.orElse(null);
		if (state != null) {
			state.setAvailable(available, now);
		}
	}

	private void ensureAvailabilityRow(UUID partnerId) {
		if (!availabilityRepository.existsById(partnerId)) {
			availabilityRepository.saveAndFlush(new DeliveryPartnerAvailability(partnerId, false, clock.instant()));
		}
	}

	private void record(
			DeliveryAssignment assignment,
			UUID actorId,
			String action,
			DeliveryAssignmentStatus previous,
			String reason,
			Instant now) {
		eventRepository.save(new DeliveryAssignmentEvent(
				assignment, actorId, action, previous, assignment.getStatus(), reason, now));
	}

	private DeliveryAssignmentPage page(Page<DeliveryAssignment> assignments, UUID viewerId) {
		return new DeliveryAssignmentPage(
				assignments.getContent().stream().map(assignment -> response(assignment, viewerId)).toList(),
				assignments.getNumber(),
				assignments.getSize(),
				assignments.getTotalElements(),
				assignments.getTotalPages(),
				assignments.isLast());
	}

	private DeliveryAssignmentResponse response(DeliveryAssignment assignment, UUID viewerId) {
		FoodAllocation allocation = assignment.getAllocation();
		FoodListing listing = listingRepository.findById(allocation.getListingId())
				.orElseThrow(this::listingNotFound);
		UserProfile recipientProfile = userProfileRepository.findById(allocation.getRecipientId()).orElse(null);
		boolean assignedPartner = viewerId.equals(assignment.getPartnerId());
		boolean provider = viewerId.equals(listing.getProviderId());
		boolean recipient = viewerId.equals(allocation.getRecipientId());
		return new DeliveryAssignmentResponse(
				assignment.getId(),
				allocation.getId(),
				listing.getId(),
				allocation.getRecipientId(),
				assignment.getPartnerId(),
				assignment.getStatus(),
				allocation.getQuantityReserved(),
				listing.getQuantityUnit(),
				assignedPartner || provider ? listing.getPickupLatitude() : null,
				assignedPartner || provider ? listing.getPickupLongitude() : null,
				assignedPartner || recipient ? recipientProfile == null ? null : recipientProfile.getLatitude() : null,
				assignedPartner || recipient ? recipientProfile == null ? null : recipientProfile.getLongitude() : null,
				listing.getPickupCity(),
				recipientProfile == null ? null : recipientProfile.getCity(),
				assignedPartner || provider ? listing.getPickupAddress() : null,
				assignedPartner || recipient ? address(recipientProfile) : null,
				listing.getPickupDeadline(),
				assignment.getAssignedAt(),
				assignment.getPickedUpAt(),
				assignment.getDeliveredAt(),
				assignment.getQuantityDelivered(),
				assignment.getCreatedAt(),
				assignment.getUpdatedAt());
	}

	private String address(UserProfile profile) {
		if (profile == null) {
			return null;
		}
		return Stream.of(
						profile.getAddressLine1(),
						profile.getAddressLine2(),
						profile.getCity(),
						profile.getRegion(),
						profile.getPostalCode(),
						profile.getCountryCode())
				.filter(value -> value != null && !value.isBlank())
				.map(String::trim)
				.collect(Collectors.joining(", "));
	}

	private DeliveryAvailabilityResponse availabilityResponse(DeliveryPartnerAvailability state) {
		return new DeliveryAvailabilityResponse(
				state.getPartnerId(), state.isAvailable(), state.getUpdatedAt());
	}

	private User requireActivePartner(UUID partnerId) {
		User user = userRepository.findById(partnerId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.DELIVERY_PARTNER) {
			throw forbidden();
		}
		return user;
	}

	private User requireVerifiedPartner(UUID partnerId) {
		User user = requireActivePartner(partnerId);
		UserProfile profile = userProfileRepository.findById(partnerId).orElseThrow(this::partnerNotVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw partnerNotVerified();
		}
		return user;
	}

	private User requireVerifiedProvider(UUID providerId) {
		User user = userRepository.findById(providerId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.FOOD_PROVIDER) {
			throw forbidden();
		}
		UserProfile profile = userProfileRepository.findById(providerId)
				.orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "provider_not_verified",
						"A verified provider profile is required."));
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw new ApiException(HttpStatus.FORBIDDEN, "provider_not_verified",
					"A verified provider profile is required.");
		}
		return user;
	}

	private User requireVerifiedRecipient(UUID recipientId) {
		User user = userRepository.findById(recipientId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.ANIMAL_NGO && user.getRole() != UserRole.INDIVIDUAL_FEEDER) {
			throw forbidden();
		}
		UserProfile profile = userProfileRepository.findById(recipientId)
				.orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
						"A verified recipient profile is required."));
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
					"A verified recipient profile is required.");
		}
		return user;
	}

	private void requireAdmin(UUID adminId) {
		User admin = userRepository.findById(adminId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (admin.getRole() != UserRole.ADMIN) {
			throw forbidden();
		}
	}

	private void validatePage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page",
					"Page must be non-negative and size must be 1 to 50.");
		}
	}

	private String normalizeAdminSearch(String search) {
		if (search == null || search.isBlank()) {
			return "";
		}
		String normalized = search.trim().toLowerCase(Locale.ROOT);
		if (normalized.length() > 100 || !normalized.matches("[\\p{L}\\p{N} ._-]+")) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_search",
					"Search must be 1 to 100 letters, digits, spaces, dots, underscores, or hyphens.");
		}
		return normalized;
	}

	private String normalize(String value) {
		return value == null ? null : value.trim();
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException forbidden() {
		return new ApiException(HttpStatus.FORBIDDEN, "forbidden",
				"The authenticated role cannot perform this action.");
	}

	private ApiException partnerNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "partner_not_verified",
				"A verified delivery-partner profile is required.");
	}

	private ApiException assignmentNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "delivery_assignment_not_found",
				"The delivery assignment was not found.");
	}

	private ApiException listingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_listing_not_found",
				"The food listing was not found.");
	}

	private ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}

	private record AssignmentContext(
			DeliveryAssignment assignment,
			FoodListing listing,
			FoodAllocation allocation) {
	}
}
