package com.feedconnect.backend.users.entity;

import java.math.BigDecimal;
import java.util.UUID;

import com.feedconnect.backend.users.domain.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.MapsId;

@Entity
@Table(name = "recipient_profiles", schema = "feedconnect")
public class RecipientProfile {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private UserRole role;

	@Column(name = "organization_name", length = 150)
	private String organizationName;

	@Column(name = "animal_categories", length = 500)
	private String animalCategories;

	@Column(name = "food_requirements", length = 1000)
	private String foodRequirements;

	@Column(precision = 12, scale = 3)
	private BigDecimal capacity;

	@Column(name = "capacity_unit", length = 24)
	private String capacityUnit;

	@Column(length = 500)
	private String availability;

	protected RecipientProfile() {
	}

	public RecipientProfile(User user) {
		this.user = user;
		this.role = user.getRole();
	}

	public boolean hasSameDetails(
			String organizationName,
			String animalCategories,
			String foodRequirements,
			BigDecimal capacity,
			String capacityUnit,
			String availability) {
		return java.util.Objects.equals(this.organizationName, organizationName)
				&& java.util.Objects.equals(this.animalCategories, animalCategories)
				&& java.util.Objects.equals(this.foodRequirements, foodRequirements)
				&& sameNumber(this.capacity, capacity)
				&& java.util.Objects.equals(this.capacityUnit, capacityUnit)
				&& java.util.Objects.equals(this.availability, availability);
	}

	public void updateDetails(
			String organizationName,
			String animalCategories,
			String foodRequirements,
			BigDecimal capacity,
			String capacityUnit,
			String availability) {
		this.organizationName = organizationName;
		this.animalCategories = animalCategories;
		this.foodRequirements = foodRequirements;
		this.capacity = capacity;
		this.capacityUnit = capacityUnit;
		this.availability = availability;
	}

	private boolean sameNumber(BigDecimal left, BigDecimal right) {
		return left == null ? right == null : right != null && left.compareTo(right) == 0;
	}

	public UUID getUserId() {
		return userId;
	}

	public UserRole getRole() {
		return role;
	}

	public String getOrganizationName() {
		return organizationName;
	}

	public String getAnimalCategories() {
		return animalCategories;
	}

	public String getFoodRequirements() {
		return foodRequirements;
	}

	public BigDecimal getCapacity() {
		return capacity;
	}

	public String getCapacityUnit() {
		return capacityUnit;
	}

	public String getAvailability() {
		return availability;
	}
}
