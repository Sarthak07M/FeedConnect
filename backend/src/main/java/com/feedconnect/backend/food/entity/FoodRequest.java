package com.feedconnect.backend.food.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodRequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "food_requests", schema = "feedconnect")
public class FoodRequest {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "listing_id", nullable = false, updatable = false)
	private UUID listingId;

	@Column(name = "recipient_id", nullable = false, updatable = false)
	private UUID recipientId;

	@Column(name = "requirement_id", nullable = false, updatable = false)
	private UUID requirementId;

	@Column(name = "requested_quantity", nullable = false, precision = 12, scale = 3)
	private BigDecimal requestedQuantity;

	@Column(name = "quantity_unit", nullable = false, length = 24)
	private String quantityUnit;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private FoodRequestStatus status = FoodRequestStatus.REQUESTED;

	@Column(name = "accepted_at")
	private Instant acceptedAt;

	@Column(name = "decided_by")
	private UUID decidedBy;

	@Column(name = "decision_reason", length = 500)
	private String decisionReason;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected FoodRequest() {
	}

	public FoodRequest(
			UUID listingId,
			UUID recipientId,
			UUID requirementId,
			BigDecimal requestedQuantity,
			String quantityUnit,
			Instant now) {
		this.listingId = listingId;
		this.recipientId = recipientId;
		this.requirementId = requirementId;
		this.requestedQuantity = requestedQuantity;
		this.quantityUnit = quantityUnit;
		createdAt = now;
		updatedAt = now;
	}

	public void accept(UUID actorId, Instant now) {
		status = FoodRequestStatus.ACCEPTED;
		acceptedAt = now;
		decidedBy = actorId;
		decisionReason = null;
		updatedAt = now;
	}

	public void reject(UUID actorId, String reason, Instant now) {
		status = FoodRequestStatus.REJECTED;
		decidedBy = actorId;
		decisionReason = reason;
		updatedAt = now;
	}

	public void cancel(UUID actorId, String reason, Instant now) {
		status = FoodRequestStatus.CANCELLED;
		decidedBy = actorId;
		decisionReason = reason;
		updatedAt = now;
	}

	public void expire(Instant now) {
		status = FoodRequestStatus.EXPIRED;
		decidedBy = null;
		decisionReason = "Pickup deadline passed.";
		updatedAt = now;
	}

	public UUID getId() {
		return id;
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

	public BigDecimal getRequestedQuantity() {
		return requestedQuantity;
	}

	public String getQuantityUnit() {
		return quantityUnit;
	}

	public FoodRequestStatus getStatus() {
		return status;
	}

	public Instant getAcceptedAt() {
		return acceptedAt;
	}

	public UUID getDecidedBy() {
		return decidedBy;
	}

	public String getDecisionReason() {
		return decisionReason;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
