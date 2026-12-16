package com.feedconnect.backend.food.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodEligibilityStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.users.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "food_listings", schema = "feedconnect")
public class FoodListing {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "provider_id", nullable = false, updatable = false)
	private User provider;

	@Column(nullable = false, length = 150)
	private String title;

	@Column(length = 1000)
	private String description;

	@Column(nullable = false, columnDefinition = "text")
	private String ingredients;

	@Column(name = "quantity_total", nullable = false, precision = 12, scale = 3)
	private BigDecimal quantityTotal;

	@Column(name = "quantity_remaining", nullable = false, precision = 12, scale = 3)
	private BigDecimal quantityRemaining;

	@Column(name = "quantity_unit", nullable = false, length = 24)
	private String quantityUnit;

	@Column(name = "prepared_at", nullable = false)
	private Instant preparedAt;

	@Column(name = "storage_conditions", nullable = false, length = 500)
	private String storageConditions;

	@Column(name = "pickup_deadline", nullable = false)
	private Instant pickupDeadline;

	@Column(name = "pickup_address", nullable = false, length = 300)
	private String pickupAddress;

	@Column(name = "pickup_city", nullable = false, length = 120)
	private String pickupCity;

	@Column(name = "pickup_latitude", nullable = false, precision = 9, scale = 6)
	private BigDecimal pickupLatitude;

	@Column(name = "pickup_longitude", nullable = false, precision = 9, scale = 6)
	private BigDecimal pickupLongitude;

	@Column(name = "ingredients_disclosed", nullable = false)
	private boolean ingredientsDisclosed;

	@Column(name = "storage_details_disclosed", nullable = false)
	private boolean storageDetailsDisclosed;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private FoodListingStatus status = FoodListingStatus.DRAFT;

	@Enumerated(EnumType.STRING)
	@Column(name = "eligibility_status", nullable = false, length = 24)
	private FoodEligibilityStatus eligibilityStatus = FoodEligibilityStatus.PENDING_REVIEW;

	@OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<FoodListingSuitability> suitability = new ArrayList<>();

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected FoodListing() {
	}

	public FoodListing(User provider, Instant now) {
		this.provider = provider;
		createdAt = now;
		updatedAt = now;
	}

	public void updateDetails(
			String title,
			String description,
			String ingredients,
			BigDecimal quantity,
			String unit,
			Instant preparedAt,
			String storageConditions,
			Instant pickupDeadline,
			String pickupAddress,
			String pickupCity,
			BigDecimal pickupLatitude,
			BigDecimal pickupLongitude,
			boolean ingredientsDisclosed,
			boolean storageDetailsDisclosed,
			FoodEligibilityStatus eligibilityStatus,
			List<FoodListingSuitability> suitability,
			Instant now) {
		this.title = title;
		this.description = description;
		this.ingredients = ingredients;
		this.quantityTotal = quantity;
		this.quantityRemaining = quantity;
		this.quantityUnit = unit;
		this.preparedAt = preparedAt;
		this.storageConditions = storageConditions;
		this.pickupDeadline = pickupDeadline;
		this.pickupAddress = pickupAddress;
		this.pickupCity = pickupCity;
		this.pickupLatitude = pickupLatitude;
		this.pickupLongitude = pickupLongitude;
		this.ingredientsDisclosed = ingredientsDisclosed;
		this.storageDetailsDisclosed = storageDetailsDisclosed;
		this.eligibilityStatus = eligibilityStatus;
		this.suitability.clear();
		this.suitability.addAll(suitability);
		updatedAt = now;
	}

	public void publish(Instant now) {
		status = FoodListingStatus.ACTIVE;
		updatedAt = now;
	}

	public void withdraw(Instant now) {
		status = FoodListingStatus.WITHDRAWN;
		updatedAt = now;
	}

	public void expire(Instant now) {
		status = FoodListingStatus.EXPIRED;
		updatedAt = now;
	}

	public void reserve(BigDecimal quantity, Instant now) {
		quantityRemaining = quantityRemaining.subtract(quantity);
		status = quantityRemaining.signum() == 0
				? FoodListingStatus.ALLOCATED
				: FoodListingStatus.PARTIALLY_ALLOCATED;
		updatedAt = now;
	}

	public void release(BigDecimal quantity, Instant now) {
		quantityRemaining = quantityRemaining.add(quantity);
		status = quantityRemaining.compareTo(quantityTotal) == 0
				? FoodListingStatus.ACTIVE
				: FoodListingStatus.PARTIALLY_ALLOCATED;
		updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProviderId() {
		return provider.getId();
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public String getIngredients() {
		return ingredients;
	}

	public BigDecimal getQuantityTotal() {
		return quantityTotal;
	}

	public BigDecimal getQuantityRemaining() {
		return quantityRemaining;
	}

	public String getQuantityUnit() {
		return quantityUnit;
	}

	public Instant getPreparedAt() {
		return preparedAt;
	}

	public String getStorageConditions() {
		return storageConditions;
	}

	public Instant getPickupDeadline() {
		return pickupDeadline;
	}

	public String getPickupAddress() {
		return pickupAddress;
	}

	public String getPickupCity() {
		return pickupCity;
	}

	public BigDecimal getPickupLatitude() {
		return pickupLatitude;
	}

	public BigDecimal getPickupLongitude() {
		return pickupLongitude;
	}

	public boolean isIngredientsDisclosed() {
		return ingredientsDisclosed;
	}

	public boolean isStorageDetailsDisclosed() {
		return storageDetailsDisclosed;
	}

	public FoodListingStatus getStatus() {
		return status;
	}

	public FoodEligibilityStatus getEligibilityStatus() {
		return eligibilityStatus;
	}

	public List<FoodListingSuitability> getSuitability() {
		return List.copyOf(suitability);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
