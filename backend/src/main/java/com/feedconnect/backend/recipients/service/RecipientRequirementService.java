package com.feedconnect.backend.recipients.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.repository.FoodAllocationRepository;
import com.feedconnect.backend.food.repository.FoodRequestRepository;
import com.feedconnect.backend.recipients.dto.RecipientRequirementResponse;
import com.feedconnect.backend.recipients.dto.RecipientRequirementsUpdateRequest;
import com.feedconnect.backend.recipients.entity.RecipientRequirement;
import com.feedconnect.backend.recipients.entity.RecipientRequirementEvent;
import com.feedconnect.backend.recipients.repository.RecipientRequirementEventRepository;
import com.feedconnect.backend.recipients.repository.RecipientRequirementRepository;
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
public class RecipientRequirementService {

	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final RecipientRequirementRepository requirementRepository;
	private final RecipientRequirementEventRepository eventRepository;
	private final FoodRequestRepository requestRepository;
	private final FoodAllocationRepository allocationRepository;
	private final Clock clock;

	public RecipientRequirementService(
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			RecipientRequirementRepository requirementRepository,
			RecipientRequirementEventRepository eventRepository,
			FoodRequestRepository requestRepository,
			FoodAllocationRepository allocationRepository,
			Clock clock) {
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.requirementRepository = requirementRepository;
		this.eventRepository = eventRepository;
		this.requestRepository = requestRepository;
		this.allocationRepository = allocationRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<RecipientRequirementResponse> getRequirements(UUID recipientId) {
		requireVerifiedRecipient(recipientId);
		return requirementRepository.findByRecipientUserIdOrderByAnimalCategoryAscFoodRequirementAsc(recipientId)
				.stream()
				.map(this::response)
				.toList();
	}

	@Transactional
	public List<RecipientRequirementResponse> replaceRequirements(
			UUID recipientId,
			RecipientRequirementsUpdateRequest request) {
		requireVerifiedRecipient(recipientId);
		User lockedRecipient = userRepository.findByIdForUpdate(recipientId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (!isRecipientRole(lockedRecipient.getRole())) {
			throw forbidden();
		}

		List<RecipientRequirement> existing = requirementRepository.findByRecipientUserIdForUpdate(recipientId);
		Map<String, RecipientRequirement> existingByKey = new HashMap<>();
		for (RecipientRequirement requirement : existing) {
			existingByKey.put(key(
					requirement.getAnimalCategory(),
					requirement.getFoodRequirement(),
					requirement.getCapacityUnit()), requirement);
		}

		Set<String> incomingKeys = new HashSet<>();
		List<RecipientRequirement> updated = new ArrayList<>();
		Instant now = clock.instant();
		for (RecipientRequirementsUpdateRequest.Requirement item : request.requirements()) {
			String animalCategory = normalizeTag(item.animalCategory());
			String foodRequirement = normalizeTag(item.foodRequirement());
			String capacityUnit = normalizeUnit(item.capacityUnit());
			String requirementKey = key(animalCategory, foodRequirement, capacityUnit);
			if (!incomingKeys.add(requirementKey)) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "duplicate_recipient_requirement",
						"Recipient requirement labels and units must be unique.");
			}

			RecipientRequirement current = existingByKey.remove(requirementKey);
			if (current == null) {
				current = requirementRepository.save(new RecipientRequirement(
						recipientId,
						animalCategory,
						foodRequirement,
						item.capacity(),
						capacityUnit,
						item.available(),
						normalize(item.availabilityNotes()),
						now));
				eventRepository.save(new RecipientRequirementEvent(current, recipientId, "CREATED", now));
			} else {
				validateCapacity(current, item.capacity());
				current.update(item.capacity(), item.available(), normalize(item.availabilityNotes()), now);
				eventRepository.save(new RecipientRequirementEvent(current, recipientId, "UPDATED", now));
			}
			updated.add(current);
		}

		for (RecipientRequirement removed : existingByKey.values()) {
			if (requestRepository.existsByRequirementId(removed.getId())) {
				throw new ApiException(HttpStatus.CONFLICT, "requirement_has_requests",
						"A requirement with request history cannot be removed; mark it unavailable instead.");
			}
			if (removed.isAvailable()) {
				removed.update(removed.getCapacity(), false, removed.getAvailabilityNotes(), now);
				eventRepository.save(new RecipientRequirementEvent(removed, recipientId, "REMOVED", now));
			}
		}
		return updated.stream().map(this::response).toList();
	}

	private void validateCapacity(RecipientRequirement requirement, java.math.BigDecimal capacity) {
		java.math.BigDecimal reserved = allocationRepository.sumReservedByRequirementId(requirement.getId());
		if (reserved != null && capacity.compareTo(reserved) < 0) {
			throw new ApiException(HttpStatus.CONFLICT, "capacity_below_reserved_quantity",
					"Capacity cannot be reduced below quantities in active allocations.");
		}
	}

	private User requireVerifiedRecipient(UUID recipientId) {
		User recipient = userRepository.findById(recipientId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		if (!isRecipientRole(recipient.getRole())) {
			throw forbidden();
		}
		UserProfile profile = userProfileRepository.findById(recipientId).orElseThrow(this::notVerified);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.VERIFIED) {
			throw notVerified();
		}
		return recipient;
	}

	private boolean isRecipientRole(UserRole role) {
		return role == UserRole.ANIMAL_NGO || role == UserRole.INDIVIDUAL_FEEDER;
	}

	private String key(String animalCategory, String foodRequirement, String unit) {
		return animalCategory + "\u0000" + foodRequirement + "\u0000" + unit;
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

	private RecipientRequirementResponse response(RecipientRequirement requirement) {
		return new RecipientRequirementResponse(
				requirement.getId(),
				requirement.getAnimalCategory(),
				requirement.getFoodRequirement(),
				requirement.getCapacity(),
				requirement.getCapacityUnit(),
				requirement.isAvailable(),
				requirement.getAvailabilityNotes(),
				requirement.getCreatedAt(),
				requirement.getUpdatedAt());
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException forbidden() {
		return new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Recipient access is required.");
	}

	private ApiException notVerified() {
		return new ApiException(HttpStatus.FORBIDDEN, "recipient_not_verified",
				"A verified recipient profile is required for discovery and requests.");
	}
}
