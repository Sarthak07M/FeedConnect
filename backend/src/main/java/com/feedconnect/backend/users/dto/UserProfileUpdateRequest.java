package com.feedconnect.backend.users.dto;

import java.math.BigDecimal;

import com.feedconnect.backend.users.domain.PartnerType;
import com.feedconnect.backend.users.domain.ProviderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserProfileUpdateRequest(
		@Size(max = 120) String contactName,
		@Size(max = 32) @Pattern(regexp = "^(?:$|[+0-9][0-9 ()-]{6,23})$") String phoneNumber,
		@Size(max = 200) String addressLine1,
		@Size(max = 200) String addressLine2,
		@Size(max = 120) String city,
		@Size(max = 120) String region,
		@Size(max = 24) String postalCode,
		@Size(max = 2) @Pattern(regexp = "^(?:$|[A-Za-z]{2})$") String countryCode,
		@Digits(integer = 3, fraction = 6) @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
		@Digits(integer = 3, fraction = 6) @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
		@Valid ProviderDetails provider,
		@Valid RecipientDetails recipient,
		@Valid DeliveryPartnerDetails deliveryPartner) {

	public record ProviderDetails(
			@Size(max = 150) String organizationName,
			ProviderType providerType) {
	}

	public record RecipientDetails(
			@Size(max = 150) String organizationName,
			@Size(max = 500) String animalCategories,
			@Size(max = 1000) String foodRequirements,
			@Digits(integer = 9, fraction = 3) @Positive BigDecimal capacity,
			@Size(max = 24) String capacityUnit,
			@Size(max = 500) String availability) {
	}

	public record DeliveryPartnerDetails(
			PartnerType partnerType,
			@Size(max = 48) String transportMode,
			@Size(max = 500) String availability) {
	}
}
