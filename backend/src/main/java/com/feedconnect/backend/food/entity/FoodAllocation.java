package com.feedconnect.backend.food.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "food_allocations", schema = "feedconnect")
public class FoodAllocation {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "request_id", nullable = false, updatable = false, unique = true)
	private UUID requestId;

	@Column(name = "listing_id", nullable = false, updatable = false)
	private UUID listingId;

	@Column(name = "recipient_id", nullable = false, updatable = false)
	private UUID recipientId;

	@Column(name = "requirement_id", nullable = false, updatable = false)
	private UUID requirementId;

	@Column(name = "quantity_reserved", nullable = false, precision = 12, scale = 3)
	private BigDecimal quantityReserved;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private FoodAllocationStatus status;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected FoodAllocation() {
	}

	public FoodAllocation(
			UUID requestId,
			UUID listingId,
			UUID recipientId,
			UUID requirementId,
			BigDecimal quantityReserved,
			Instant now) {
		this.requestId = requestId;
		this.listingId = listingId;
		this.recipientId = recipientId;
		this.requirementId = requirementId;
		this.quantityReserved = quantityReserved;
		this.status = FoodAllocationStatus.RESERVED;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void cancel(Instant now) {
		status = FoodAllocationStatus.CANCELLED;
		updatedAt = now;
	}

	public void expire(Instant now) {
		status = FoodAllocationStatus.EXPIRED;
		updatedAt = now;
	}

	public void delivered(Instant now) {
		status = FoodAllocationStatus.DELIVERED;
		updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getRequestId() {
		return requestId;
	}

	public UUID getListingId() {
		return listingId;
	}

	public UUID getRecipientId() {
		return recipientId;
	}

	public UUID getRequirementId() {
		return requirementId;
	}

	public BigDecimal getQuantityReserved() {
		return quantityReserved;
	}

	public FoodAllocationStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
