package com.feedconnect.backend.delivery.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.food.entity.FoodAllocation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "delivery_assignments", schema = "feedconnect")
public class DeliveryAssignment {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "allocation_id", nullable = false, updatable = false, unique = true)
	private FoodAllocation allocation;

	@Column(name = "partner_id")
	private UUID partnerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private DeliveryAssignmentStatus status;

	@Column(name = "assigned_at")
	private Instant assignedAt;

	@Column(name = "picked_up_at")
	private Instant pickedUpAt;

	@Column(name = "delivered_at")
	private Instant deliveredAt;

	@Column(name = "delivery_confirmed_by")
	private UUID deliveryConfirmedBy;

	@Column(name = "quantity_delivered", precision = 12, scale = 3)
	private BigDecimal quantityDelivered;

	@Column(name = "delivery_notes", length = 500)
	private String deliveryNotes;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected DeliveryAssignment() {
	}

	public DeliveryAssignment(FoodAllocation allocation, Instant now) {
		this.allocation = allocation;
		status = DeliveryAssignmentStatus.OPEN;
		createdAt = now;
		updatedAt = now;
	}

	public void assign(UUID partnerId, Instant now) {
		this.partnerId = partnerId;
		status = DeliveryAssignmentStatus.ASSIGNED;
		assignedAt = now;
		updatedAt = now;
	}

	public void reject(Instant now) {
		status = DeliveryAssignmentStatus.REJECTED;
		updatedAt = now;
	}

	public void reassign(Instant now) {
		partnerId = null;
		status = DeliveryAssignmentStatus.OPEN;
		assignedAt = null;
		updatedAt = now;
	}

	public void markPickedUp(Instant now) {
		status = DeliveryAssignmentStatus.PICKED_UP;
		pickedUpAt = now;
		updatedAt = now;
	}

	public void markDelivered(UUID recipientId, BigDecimal quantityDelivered, String notes, Instant now) {
		status = DeliveryAssignmentStatus.DELIVERED;
		deliveryConfirmedBy = recipientId;
		this.quantityDelivered = quantityDelivered;
		deliveryNotes = notes;
		deliveredAt = now;
		updatedAt = now;
	}

	public void markFailed(Instant now) {
		status = DeliveryAssignmentStatus.FAILED;
		updatedAt = now;
	}

	public void cancel(Instant now) {
		status = DeliveryAssignmentStatus.CANCELLED;
		updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public FoodAllocation getAllocation() {
		return allocation;
	}

	public UUID getPartnerId() {
		return partnerId;
	}

	public DeliveryAssignmentStatus getStatus() {
		return status;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}

	public Instant getPickedUpAt() {
		return pickedUpAt;
	}

	public Instant getDeliveredAt() {
		return deliveredAt;
	}

	public UUID getDeliveryConfirmedBy() {
		return deliveryConfirmedBy;
	}

	public BigDecimal getQuantityDelivered() {
		return quantityDelivered;
	}

	public String getDeliveryNotes() {
		return deliveryNotes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
