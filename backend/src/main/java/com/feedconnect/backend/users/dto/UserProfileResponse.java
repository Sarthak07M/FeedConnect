package com.feedconnect.backend.users.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.PartnerType;
import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.domain.ProviderType;
import com.feedconnect.backend.users.domain.UserRole;

public record UserProfileResponse(
		UUID userId,
		String email,
		UserRole role,
		AccountStatus accountStatus,
		String contactName,
		String phoneNumber,
		String addressLine1,
		String addressLine2,
		String city,
		String region,
		String postalCode,
		String countryCode,
		BigDecimal latitude,
		BigDecimal longitude,
		boolean profileComplete,
		ProfileVerificationStatus verificationStatus,
		String verificationNotes,
		Instant createdAt,
		Instant updatedAt,
		ProviderDetails provider,
		RecipientDetails recipient,
		DeliveryPartnerDetails deliveryPartner) {

	public record ProviderDetails(String organizationName, ProviderType providerType) {
	}

	public record RecipientDetails(
			String organizationName,
			String animalCategories,
			String foodRequirements,
			BigDecimal capacity,
			String capacityUnit,
			String availability) {
	}

	public record DeliveryPartnerDetails(
			PartnerType partnerType,
			String transportMode,
			String availability) {
	}
}
