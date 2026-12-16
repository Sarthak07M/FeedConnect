package com.feedconnect.backend.recipients.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "recipient_requirements", schema = "feedconnect")
public class RecipientRequirement {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "recipient_user_id", nullable = false, updatable = false)
	private UUID recipientUserId;

	@Column(name = "animal_category", nullable = false, length = 80)
	private String animalCategory;

	@Column(name = "food_requirement", nullable = false, length = 80)
	private String foodRequirement;

	@Column(nullable = false, precision = 12, scale = 3)
	private BigDecimal capacity;

	@Column(name = "capacity_unit", nullable = false, length = 24)
	private String capacityUnit;

	@Column(nullable = false)
	private boolean available;

	@Column(name = "availability_notes", length = 500)
	private String availabilityNotes;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected RecipientRequirement() {
	}

	public RecipientRequirement(
			UUID recipientUserId,
			String animalCategory,
			String foodRequirement,
			BigDecimal capacity,
			String capacityUnit,
			boolean available,
			String availabilityNotes,
			Instant now) {
		this.recipientUserId = recipientUserId;
		this.animalCategory = animalCategory;
		this.foodRequirement = foodRequirement;
		this.capacity = capacity;
		this.capacityUnit = capacityUnit;
		this.available = available;
		this.availabilityNotes = availabilityNotes;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void update(
			BigDecimal capacity,
			boolean available,
			String availabilityNotes,
			Instant now) {
		this.capacity = capacity;
		this.available = available;
		this.availabilityNotes = availabilityNotes;
		updatedAt = now;
	}

	@PrePersist
	void initializeTimestamps() {
		Instant now = Instant.now();
		if (createdAt == null) {
			createdAt = now;
		}
		if (updatedAt == null) {
			updatedAt = now;
		}
	}

	@PreUpdate
	void updateTimestamp() {
		updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public UUID getRecipientUserId() {
		return recipientUserId;
	}

	public String getAnimalCategory() {
		return animalCategory;
	}

	public String getFoodRequirement() {
		return foodRequirement;
	}

	public BigDecimal getCapacity() {
		return capacity;
	}

	public String getCapacityUnit() {
		return capacityUnit;
	}

	public boolean isAvailable() {
		return available;
	}

	public String getAvailabilityNotes() {
		return availabilityNotes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
