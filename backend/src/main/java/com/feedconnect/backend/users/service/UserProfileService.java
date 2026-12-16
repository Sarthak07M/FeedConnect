package com.feedconnect.backend.users.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.feedconnect.backend.auth.repository.RefreshTokenRepository;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.notifications.domain.NotificationType;
import com.feedconnect.backend.notifications.service.NotificationService;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.PartnerType;
import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.domain.ProviderType;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.dto.AccountStatusRequest;
import com.feedconnect.backend.users.dto.AccountStatusResponse;
import com.feedconnect.backend.users.dto.ProfileVerificationQueueItem;
import com.feedconnect.backend.users.dto.ProfileVerificationQueuePage;
import com.feedconnect.backend.users.dto.UserProfileResponse;
import com.feedconnect.backend.users.dto.UserProfileUpdateRequest;
import com.feedconnect.backend.users.dto.VerificationDecisionRequest;
import com.feedconnect.backend.users.entity.AccountStatusEvent;
import com.feedconnect.backend.users.entity.DeliveryPartnerProfile;
import com.feedconnect.backend.users.entity.ProfileVerificationEvent;
import com.feedconnect.backend.users.entity.ProviderProfile;
import com.feedconnect.backend.users.entity.RecipientProfile;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.entity.UserProfile;
import com.feedconnect.backend.users.repository.AccountStatusEventRepository;
import com.feedconnect.backend.users.repository.DeliveryPartnerProfileRepository;
import com.feedconnect.backend.users.repository.ProfileVerificationEventRepository;
import com.feedconnect.backend.users.repository.ProviderProfileRepository;
import com.feedconnect.backend.users.repository.RecipientProfileRepository;
import com.feedconnect.backend.users.repository.UserProfileRepository;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileService {

	private static final int MAX_PAGE_SIZE = 50;

	private final UserRepository userRepository;
	private final UserProfileRepository userProfileRepository;
	private final ProviderProfileRepository providerProfileRepository;
	private final RecipientProfileRepository recipientProfileRepository;
	private final DeliveryPartnerProfileRepository deliveryPartnerProfileRepository;
	private final ProfileVerificationEventRepository verificationEventRepository;
	private final AccountStatusEventRepository accountStatusEventRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final NotificationService notificationService;
	private final Clock clock;

	public UserProfileService(
			UserRepository userRepository,
			UserProfileRepository userProfileRepository,
			ProviderProfileRepository providerProfileRepository,
			RecipientProfileRepository recipientProfileRepository,
			DeliveryPartnerProfileRepository deliveryPartnerProfileRepository,
			ProfileVerificationEventRepository verificationEventRepository,
			AccountStatusEventRepository accountStatusEventRepository,
			RefreshTokenRepository refreshTokenRepository,
			NotificationService notificationService,
			Clock clock) {
		this.userRepository = userRepository;
		this.userProfileRepository = userProfileRepository;
		this.providerProfileRepository = providerProfileRepository;
		this.recipientProfileRepository = recipientProfileRepository;
		this.deliveryPartnerProfileRepository = deliveryPartnerProfileRepository;
		this.verificationEventRepository = verificationEventRepository;
		this.accountStatusEventRepository = accountStatusEventRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getMyProfile(UUID userId) {
		User user = findActiveUser(userId);
		UserProfile profile = userProfileRepository.findById(userId).orElse(null);
		return response(user, profile);
	}

	@Transactional
	public UserProfileResponse saveMyProfile(UUID userId, UserProfileUpdateRequest request) {
		User user = userRepository.findByIdForUpdate(userId)
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
		validateRoleDetails(user.getRole(), request);
		validateCoordinates(request);

		UserProfile existing = userProfileRepository.findByUserIdForUpdate(userId).orElse(null);
		boolean isNew = existing == null;
		UserProfile profile = isNew ? new UserProfile(user) : existing;

		boolean changed = isNew || !profile.hasSameContactDetails(
				normalize(request.contactName()),
				normalize(request.phoneNumber()),
				normalize(request.addressLine1()),
				normalize(request.addressLine2()),
				normalize(request.city()),
				normalize(request.region()),
				normalize(request.postalCode()),
				normalizeCountry(request.countryCode()),
				request.latitude(),
				request.longitude());

		ProviderProfile provider = null;
		RecipientProfile recipient = null;
		DeliveryPartnerProfile deliveryPartner = null;

		switch (user.getRole()) {
			case FOOD_PROVIDER -> {
				provider = providerProfileRepository.findByUserId(userId)
						.orElseGet(() -> new ProviderProfile(user));
				UserProfileUpdateRequest.ProviderDetails details = request.provider();
				String organizationName = details == null ? null : normalize(details.organizationName());
				ProviderType providerType = details == null ? null : details.providerType();
				changed |= provider.getUserId() == null || !provider.hasSameDetails(organizationName, providerType);
				provider.updateDetails(organizationName, providerType);
			}
			case ANIMAL_NGO, INDIVIDUAL_FEEDER -> {
				recipient = recipientProfileRepository.findByUserId(userId)
						.orElseGet(() -> new RecipientProfile(user));
				UserProfileUpdateRequest.RecipientDetails details = request.recipient();
				String organizationName = details == null ? null : normalize(details.organizationName());
				String animalCategories = details == null ? null : normalize(details.animalCategories());
				String foodRequirements = details == null ? null : normalize(details.foodRequirements());
				var capacity = details == null ? null : details.capacity();
				String capacityUnit = details == null ? null : normalize(details.capacityUnit());
				String availability = details == null ? null : normalize(details.availability());
				changed |= recipient.getUserId() == null || !recipient.hasSameDetails(
						organizationName,
						animalCategories,
						foodRequirements,
						capacity,
						capacityUnit,
						availability);
				recipient.updateDetails(
						organizationName,
						animalCategories,
						foodRequirements,
						capacity,
						capacityUnit,
						availability);
			}
			case DELIVERY_PARTNER -> {
				deliveryPartner = deliveryPartnerProfileRepository.findByUserId(userId)
						.orElseGet(() -> new DeliveryPartnerProfile(user));
				UserProfileUpdateRequest.DeliveryPartnerDetails details = request.deliveryPartner();
				PartnerType partnerType = details == null ? null : details.partnerType();
				String transportMode = details == null ? null : normalize(details.transportMode());
				String availability = details == null ? null : normalize(details.availability());
				changed |= deliveryPartner.getUserId() == null
						|| !deliveryPartner.hasSameDetails(partnerType, transportMode, availability);
				deliveryPartner.updateDetails(partnerType, transportMode, availability);
			}
			case ADMIN -> {
			}
		}

		profile.updateContactDetails(
				normalize(request.contactName()),
				normalize(request.phoneNumber()),
				normalize(request.addressLine1()),
				normalize(request.addressLine2()),
				normalize(request.city()),
				normalize(request.region()),
				normalize(request.postalCode()),
				normalizeCountry(request.countryCode()),
				request.latitude(),
				request.longitude());

		if (isNew && user.getRole() != UserRole.ADMIN) {
			profile.updateVerification(ProfileVerificationStatus.PENDING, null, null, null);
			verificationEventRepository.save(new ProfileVerificationEvent(
					userId,
					userId,
					ProfileVerificationStatus.NOT_SUBMITTED.name(),
					ProfileVerificationStatus.PENDING.name(),
					"Profile submitted for verification.",
					clock.instant()));
		} else if (!isNew && user.getRole() != UserRole.ADMIN && changed
				&& profile.getVerificationStatus() != ProfileVerificationStatus.PENDING
				&& profile.getVerificationStatus() != ProfileVerificationStatus.NOT_SUBMITTED) {
			ProfileVerificationStatus previousStatus = profile.getVerificationStatus();
			profile.updateVerification(ProfileVerificationStatus.PENDING, null, null, null);
			verificationEventRepository.save(new ProfileVerificationEvent(
					userId,
					userId,
					previousStatus.name(),
					ProfileVerificationStatus.PENDING.name(),
					"Profile updated; verification is required again.",
					clock.instant()));
		} else if (!isNew && user.getRole() != UserRole.ADMIN
				&& profile.getVerificationStatus() == ProfileVerificationStatus.NOT_SUBMITTED) {
			profile.updateVerification(ProfileVerificationStatus.PENDING, null, null, null);
			verificationEventRepository.save(new ProfileVerificationEvent(
					userId,
					userId,
					ProfileVerificationStatus.NOT_SUBMITTED.name(),
					ProfileVerificationStatus.PENDING.name(),
					"Profile submitted for verification.",
					clock.instant()));
		}

		userProfileRepository.save(profile);
		if (provider != null) {
			providerProfileRepository.save(provider);
		}
		if (recipient != null) {
			recipientProfileRepository.save(recipient);
		}
		if (deliveryPartner != null) {
			deliveryPartnerProfileRepository.save(deliveryPartner);
		}
		return response(user, profile);
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getProfileForAdmin(UUID adminId, UUID targetUserId) {
		requireAdmin(adminId);
		User user = userRepository.findById(targetUserId).orElseThrow(this::userNotFound);
		UserProfile profile = userProfileRepository.findById(targetUserId).orElse(null);
		return response(user, profile);
	}

	@Transactional(readOnly = true)
	public ProfileVerificationQueuePage pendingProfiles(UUID adminId, int page, int size) {
		requireAdmin(adminId);
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
		Page<ProfileVerificationQueueItem> result = userProfileRepository.findByVerificationStatusOrderByUpdatedAtAsc(
						ProfileVerificationStatus.PENDING,
						PageRequest.of(page, size))
				.map(profile -> {
					User user = profile.getUser();
					return new ProfileVerificationQueueItem(
							user.getId(),
							user.getEmail(),
							user.getRole(),
							profile.getContactName(),
							profile.getCity(),
							isComplete(user, profile),
							profile.getVerificationStatus(),
							profile.getUpdatedAt());
				});
		return new ProfileVerificationQueuePage(
				result.getContent(),
				result.getNumber(),
				result.getSize(),
				result.getTotalElements(),
				result.getTotalPages(),
				result.isLast());
	}

	@Transactional
	public UserProfileResponse reviewVerification(
			UUID adminId,
			UUID targetUserId,
			VerificationDecisionRequest request) {
		User admin = requireAdmin(adminId);
		User target = userRepository.findById(targetUserId).orElseThrow(this::userNotFound);
		UserProfile profile = userProfileRepository.findByUserIdForUpdate(targetUserId)
				.orElseThrow(this::profileNotFound);
		if (profile.getVerificationStatus() != ProfileVerificationStatus.PENDING) {
			throw new ApiException(HttpStatus.CONFLICT, "invalid_verification_transition",
					"Only pending profiles can be reviewed.");
		}
		if (request.status() != ProfileVerificationStatus.VERIFIED
				&& request.status() != ProfileVerificationStatus.REJECTED) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_verification_status",
					"Verification decisions must be VERIFIED or REJECTED.");
		}
		if (request.status() == ProfileVerificationStatus.VERIFIED && !isComplete(target, profile)) {
			throw new ApiException(HttpStatus.CONFLICT, "profile_incomplete",
					"An incomplete profile cannot be verified.");
		}
		String reason = normalize(request.reason());
		if (request.status() == ProfileVerificationStatus.REJECTED && reason == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "rejection_reason_required",
					"A reason is required when rejecting a profile.");
		}

		Instant now = clock.instant();
		ProfileVerificationStatus previousStatus = profile.getVerificationStatus();
		profile.updateVerification(
				request.status(),
				reason,
				request.status() == ProfileVerificationStatus.VERIFIED ? admin.getId() : null,
				request.status() == ProfileVerificationStatus.VERIFIED ? now : null);
		verificationEventRepository.save(new ProfileVerificationEvent(
				targetUserId,
				adminId,
				previousStatus.name(),
				request.status().name(),
				reason,
				now));
		notificationService.create(
				targetUserId,
				NotificationType.PROFILE_VERIFICATION_UPDATED,
				"Profile verification updated",
				"Your profile verification status is now " + request.status() + ".",
				"USER_PROFILE",
				targetUserId);
		return response(target, profile);
	}

	@Transactional
	public AccountStatusResponse changeAccountStatus(
			UUID adminId,
			UUID targetUserId,
			AccountStatusRequest request) {
		User admin = requireAdmin(adminId);
		User target = userRepository.findByIdForUpdate(targetUserId).orElseThrow(this::userNotFound);
		if (adminId.equals(targetUserId) && request.status() == AccountStatus.DISABLED) {
			throw new ApiException(HttpStatus.FORBIDDEN, "self_deactivation_forbidden",
					"Administrators cannot deactivate their own account.");
		}
		AccountStatus previousStatus = target.getStatus();
		if (previousStatus == request.status()) {
			return new AccountStatusResponse(targetUserId, target.getStatus());
		}

		target.changeStatus(request.status());
		Instant now = clock.instant();
		if (request.status() == AccountStatus.DISABLED) {
			refreshTokenRepository.revokeAllForUser(targetUserId, now);
		}
		accountStatusEventRepository.save(new AccountStatusEvent(
				targetUserId,
				admin.getId(),
				previousStatus.name(),
				request.status().name(),
				normalize(request.reason()),
				now));
		if (request.status() == AccountStatus.ACTIVE) {
			notificationService.create(
					targetUserId,
					NotificationType.ACCOUNT_STATUS_UPDATED,
					"Account activated",
					"An administrator activated your account.",
					"USER_ACCOUNT",
					targetUserId);
		}
		return new AccountStatusResponse(targetUserId, target.getStatus());
	}

	private UserProfileResponse response(User user, UserProfile profile) {
		ProviderProfile provider = null;
		RecipientProfile recipient = null;
		DeliveryPartnerProfile deliveryPartner = null;
		if (user.getRole() == UserRole.FOOD_PROVIDER) {
			provider = providerProfileRepository.findByUserId(user.getId()).orElse(null);
		} else if (user.getRole() == UserRole.ANIMAL_NGO || user.getRole() == UserRole.INDIVIDUAL_FEEDER) {
			recipient = recipientProfileRepository.findByUserId(user.getId()).orElse(null);
		} else if (user.getRole() == UserRole.DELIVERY_PARTNER) {
			deliveryPartner = deliveryPartnerProfileRepository.findByUserId(user.getId()).orElse(null);
		}

		return new UserProfileResponse(
				user.getId(),
				user.getEmail(),
				user.getRole(),
				user.getStatus(),
				profile == null ? null : profile.getContactName(),
				profile == null ? null : profile.getPhoneNumber(),
				profile == null ? null : profile.getAddressLine1(),
				profile == null ? null : profile.getAddressLine2(),
				profile == null ? null : profile.getCity(),
				profile == null ? null : profile.getRegion(),
				profile == null ? null : profile.getPostalCode(),
				profile == null ? null : profile.getCountryCode(),
				profile == null ? null : profile.getLatitude(),
				profile == null ? null : profile.getLongitude(),
				profile != null && isComplete(user, profile),
				profile == null ? ProfileVerificationStatus.NOT_SUBMITTED : profile.getVerificationStatus(),
				profile == null ? null : profile.getVerificationNotes(),
				profile == null ? null : profile.getCreatedAt(),
				profile == null ? null : profile.getUpdatedAt(),
				provider == null ? null : new UserProfileResponse.ProviderDetails(
						provider.getOrganizationName(), provider.getProviderType()),
				recipient == null ? null : new UserProfileResponse.RecipientDetails(
						recipient.getOrganizationName(),
						recipient.getAnimalCategories(),
						recipient.getFoodRequirements(),
						recipient.getCapacity(),
						recipient.getCapacityUnit(),
						recipient.getAvailability()),
				deliveryPartner == null ? null : new UserProfileResponse.DeliveryPartnerDetails(
						deliveryPartner.getPartnerType(),
						deliveryPartner.getTransportMode(),
						deliveryPartner.getAvailability()));
	}

	private boolean isComplete(User user, UserProfile profile) {
		boolean contactComplete = present(profile.getContactName())
				&& present(profile.getPhoneNumber())
				&& present(profile.getAddressLine1())
				&& present(profile.getCity())
				&& present(profile.getRegion())
				&& present(profile.getPostalCode())
				&& present(profile.getCountryCode());
		if (!contactComplete) {
			return false;
		}
		return switch (user.getRole()) {
			case FOOD_PROVIDER -> providerProfileRepository.findByUserId(user.getId())
					.map(details -> present(details.getOrganizationName()) && details.getProviderType() != null)
					.orElse(false);
			case ANIMAL_NGO -> recipientProfileRepository.findByUserId(user.getId())
					.map(details -> present(details.getOrganizationName()) && recipientDetailsComplete(details))
					.orElse(false);
			case INDIVIDUAL_FEEDER -> recipientProfileRepository.findByUserId(user.getId())
					.map(this::recipientDetailsComplete)
					.orElse(false);
			case DELIVERY_PARTNER -> deliveryPartnerProfileRepository.findByUserId(user.getId())
					.map(details -> details.getPartnerType() != null && present(details.getAvailability()))
					.orElse(false);
			case ADMIN -> true;
		};
	}

	private boolean recipientDetailsComplete(RecipientProfile profile) {
		return present(profile.getAnimalCategories())
				&& present(profile.getFoodRequirements())
				&& profile.getCapacity() != null
				&& present(profile.getCapacityUnit())
				&& present(profile.getAvailability());
	}

	private User findActiveUser(UUID userId) {
		return userRepository.findById(userId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::unauthorized);
	}

	private User requireAdmin(UUID adminId) {
		User user = userRepository.findById(adminId).orElseThrow(this::unauthorized);
		if (user.getStatus() != AccountStatus.ACTIVE) {
			throw unauthorized();
		}
		if (user.getRole() != UserRole.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Administrator access is required.");
		}
		return user;
	}

	private void validateRoleDetails(UserRole role, UserProfileUpdateRequest request) {
		boolean valid = switch (role) {
			case FOOD_PROVIDER -> request.recipient() == null && request.deliveryPartner() == null;
			case ANIMAL_NGO, INDIVIDUAL_FEEDER -> request.provider() == null && request.deliveryPartner() == null;
			case DELIVERY_PARTNER -> request.provider() == null && request.recipient() == null;
			case ADMIN -> request.provider() == null
					&& request.recipient() == null
					&& request.deliveryPartner() == null;
		};
		if (!valid) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "profile_role_mismatch",
					"Profile details must match the authenticated account role.");
		}
		if (role == UserRole.INDIVIDUAL_FEEDER && request.recipient() != null
				&& present(request.recipient().organizationName())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "profile_role_mismatch",
					"Individual feeder profiles cannot include an organization name.");
		}
	}

	private void validateCoordinates(UserProfileUpdateRequest request) {
		if ((request.latitude() == null) != (request.longitude() == null)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_coordinates",
					"Latitude and longitude must be provided together.");
		}
	}

	private boolean present(String value) {
		return value != null && !value.isBlank();
	}

	private String normalize(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.trim();
	}

	private String normalizeCountry(String value) {
		String normalized = normalize(value);
		return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}

	private ApiException userNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "The requested user was not found.");
	}

	private ApiException profileNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "profile_not_found", "The user has not submitted a profile.");
	}
}
