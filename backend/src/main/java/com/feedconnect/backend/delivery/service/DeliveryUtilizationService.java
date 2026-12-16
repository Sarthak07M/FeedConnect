package com.feedconnect.backend.delivery.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.delivery.domain.FoodUtilizationStatus;
import com.feedconnect.backend.delivery.dto.DeliveryUtilizationResponse;
import com.feedconnect.backend.delivery.dto.FoodUtilizationRequest;
import com.feedconnect.backend.delivery.entity.AuditEvent;
import com.feedconnect.backend.delivery.entity.DeliveryAssignment;
import com.feedconnect.backend.delivery.entity.DeliveryUtilization;
import com.feedconnect.backend.delivery.repository.AuditEventRepository;
import com.feedconnect.backend.delivery.repository.DeliveryAssignmentRepository;
import com.feedconnect.backend.delivery.repository.DeliveryUtilizationRepository;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.notifications.domain.NotificationType;
import com.feedconnect.backend.notifications.service.NotificationService;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.entity.FoodAllocation;
import com.feedconnect.backend.food.entity.FoodListing;
import com.feedconnect.backend.food.repository.FoodAllocationRepository;
import com.feedconnect.backend.food.repository.FoodListingRepository;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.entity.UserProfile;
import com.feedconnect.backend.users.repository.UserProfileRepository;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryUtilizationService {

	private final DeliveryAssignmentRepository assignmentRepository;
	private final DeliveryUtilizationRepository utilizationRepository;
	private final AuditEventRepository auditEventRepository;
	private final FoodAllocationRepository allocationRepository;
	private final FoodListingRepository listingRepository;
	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final NotificationService notificationService;
	private final Clock clock;

	public DeliveryUtilizationService(
			DeliveryAssignmentRepository assignmentRepository,
			DeliveryUtilizationRepository utilizationRepository,
			AuditEventRepository auditEventRepository,
			FoodAllocationRepository allocationRepository,
			FoodListingRepository listingRepository,
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			NotificationService notificationService,
			Clock clock) {
		this.assignmentRepository = assignmentRepository;
		this.utilizationRepository = utilizationRepository;
		this.auditEventRepository = auditEventRepository;
		this.allocationRepository = allocationRepository;
		this.listingRepository = listingRepository;
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public DeliveryUtilizationResponse report(
			UUID recipientId, UUID assignmentId, FoodUtilizationRequest request) {
		requireVerifiedRecipient(recipientId);
		UUID listingId = assignmentRepository.findListingIdById(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		FoodListing listing = listingRepository.findByIdForUpdate(listingId)
				.orElseThrow(this::listingNotFound);
		UUID allocationId = assignmentRepository.findAllocationIdById(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		FoodAllocation allocation = allocationRepository.findByIdForUpdate(allocationId)
				.orElseThrow(this::allocationNotFound);
		DeliveryAssignment assignment = assignmentRepository.findByIdForUpdate(assignmentId)
				.orElseThrow(this::assignmentNotFound);
		if (!allocation.getRecipientId().equals(recipientId)) {
			throw assignmentNotFound();
		}
		if (assignment.getStatus() != DeliveryAssignmentStatus.DELIVERED
				|| allocation.getStatus() != FoodAllocationStatus.DELIVERED) {
			throw conflict("delivery_not_complete", "Utilization can be reported only after verified delivery.");
		}

		BigDecimal received = assignment.getQuantityDelivered();
		validate(request.status(), request.quantityUtilized(), received, request.notes());
		DeliveryUtilization existing = utilizationRepository
				.findByAssignmentIdForUpdate(assignmentId)
				.orElse(null);
		if (existing != null) {
			if (existing.getStatus() == request.status()
					&& existing.getQuantityUtilized().compareTo(request.quantityUtilized()) == 0
					&& java.util.Objects.equals(existing.getNotes(), normalize(request.notes()))) {
				return response(existing);
			}
			throw conflict("utilization_already_reported", "A utilization report already exists for this delivery.");
		}

		Instant now = clock.instant();
		DeliveryUtilization utilization = utilizationRepository.save(new DeliveryUtilization(
				assignmentId,
				recipientId,
				request.status(),
				received,
				request.quantityUtilized(),
				normalize(request.notes()),
				now));
		auditEventRepository.save(new AuditEvent(
				recipientId,
				"DELIVERY_UTILIZATION",
				assignmentId,
				"REPORTED",
				null,
				request.status().name(),
				now));
		notificationService.create(
				listing.getProviderId(),
				NotificationType.UTILIZATION_REPORTED,
				"Utilization report received",
				"The recipient submitted a delivery utilization report.",
				"DELIVERY_ASSIGNMENT",
				assignmentId);
		return response(utilization);
	}

	private void validate(
			FoodUtilizationStatus status,
			BigDecimal utilized,
			BigDecimal received,
			String notes) {
		boolean valid = switch (status) {
			case UTILIZED -> utilized.compareTo(received) == 0;
			case PARTIALLY_UTILIZED -> utilized.signum() > 0 && utilized.compareTo(received) < 0;
			case UNSUITABLE -> utilized.signum() == 0 && !isBlank(notes);
		};
		if (!valid) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_utilization",
					"Utilized quantity and notes must be consistent with the utilization status.");
		}
	}

	private void requireVerifiedRecipient(UUID recipientId) {
		User user = userRepository.findById(recipientId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (user.getRole() != UserRole.ANIMAL_NGO && user.getRole() != UserRole.INDIVIDUAL_FEEDER) {
			throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Recipient access is required.");
		}
		UserProfile profile = userProfileRepository.findById(recipientId).orElseThrow(this::recipientNotVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw recipientNotVerified();
		}
	}

	private DeliveryUtilizationResponse response(DeliveryUtilization utilization) {
		return new DeliveryUtilizationResponse(
				utilization.getId(),
				utilization.getAssignmentId(),
				utilization.getRecipientId(),
				utilization.getStatus(),
				utilization.getQuantityReceived(),
				utilization.getQuantityUtilized(),
				utilization.getNotes(),
				utilization.getReportedAt());
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private String normalize(String value) {
		return isBlank(value) ? null : value.trim();
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException recipientNotVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
				"A verified recipient profile is required.");
	}

	private ApiException assignmentNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "delivery_assignment_not_found",
				"The delivery assignment was not found.");
	}

	private ApiException listingNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "food_listing_not_found", "The food listing was not found.");
	}

	private ApiException allocationNotFound() {
		return new ApiException(HttpStatus.CONFLICT, "food_allocation_not_found",
				"The allocation was not found.");
	}

	private ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}
}
