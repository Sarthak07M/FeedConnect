package com.feedconnect.backend.food.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodAllocationStatus;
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
@Table(name = "food_allocation_events", schema = "feedconnect")
public class FoodAllocationEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "allocation_id", nullable = false)
	private FoodAllocation allocation;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(nullable = false, length = 16)
	private String action;

	@Enumerated(EnumType.STRING)
	@Column(name = "previous_status", length = 16)
	private FoodAllocationStatus previousStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "new_status", nullable = false, length = 16)
	private FoodAllocationStatus newStatus;

	@Column(length = 500)
	private String reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected FoodAllocationEvent() {
	}

	public FoodAllocationEvent(
			FoodAllocation allocation,
			UUID actorUserId,
			String action,
			FoodAllocationStatus previousStatus,
			FoodAllocationStatus newStatus,
			String reason,
			Instant occurredAt) {
		this.allocation = allocation;
		this.actorUserId = actorUserId;
		this.action = action;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.reason = reason;
		this.occurredAt = occurredAt;
	}
}
