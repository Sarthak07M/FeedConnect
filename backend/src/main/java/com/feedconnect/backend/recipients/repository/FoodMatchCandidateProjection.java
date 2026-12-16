package com.feedconnect.backend.recipients.repository;

import java.math.BigDecimal;
import java.util.UUID;

public interface FoodMatchCandidateProjection {

	UUID getRecipientId();

	UUID getRequirementId();

	String getAnimalCategory();

	String getFoodRequirement();

	BigDecimal getCapacityRemaining();

	String getCapacityUnit();

	Double getDistanceKm();
}
