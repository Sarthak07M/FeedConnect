package com.feedconnect.backend.food.service;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.dto.FoodListingRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class FoodSafetyEligibilityService {

	private final boolean developmentProvisional;
	private final boolean requireIngredientDisclosure;
	private final boolean requireStorageDisclosure;

	public FoodSafetyEligibilityService(
			@Value("${feedconnect.food.safety-policy.mode:disabled}") String mode,
			@Value("${feedconnect.food.safety-policy.require-ingredient-disclosure:true}") boolean requireIngredientDisclosure,
			@Value("${feedconnect.food.safety-policy.require-storage-disclosure:true}") boolean requireStorageDisclosure,
			Environment environment) {
		developmentProvisional = "development-provisional".equalsIgnoreCase(mode);
		this.requireIngredientDisclosure = requireIngredientDisclosure;
		this.requireStorageDisclosure = requireStorageDisclosure;
		if (developmentProvisional
				&& (!environment.acceptsProfiles(Profiles.of("development"))
						|| environment.acceptsProfiles(Profiles.of("production")))) {
			throw new IllegalStateException(
					"Provisional food eligibility is restricted to the development profile.");
		}
		if (!developmentProvisional && !"disabled".equalsIgnoreCase(mode)) {
			throw new IllegalStateException("Unsupported food safety policy mode.");
		}
	}

	public FoodEligibilityStatus evaluate(FoodListingRequest request) {
		if (!developmentProvisional) {
			return FoodEligibilityStatus.PENDING_REVIEW;
		}
		boolean complete = (!requireIngredientDisclosure || request.ingredientsDisclosed())
				&& (!requireStorageDisclosure || request.storageDetailsDisclosed());
		return complete
				? FoodEligibilityStatus.PROVISIONAL_ELIGIBLE
				: FoodEligibilityStatus.INELIGIBLE;
	}

	public void requireDevelopmentPolicy() {
		if (!developmentProvisional) {
			throw new ApiException(
					HttpStatus.CONFLICT,
					"safety_policy_unavailable",
					"Publishing is disabled until a qualified-reviewed food eligibility policy is configured.");
		}
	}
}
