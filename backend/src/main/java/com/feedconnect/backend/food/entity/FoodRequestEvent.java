package com.feedconnect.backend.food.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodRequestStatus;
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
@Table(name = "food_request_events", schema = "feedconnect")
public class FoodRequestEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "request_id", nullable = false)
	private FoodRequest request;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(nullable = false, length = 16)
	private String action;

	@Enumerated(EnumType.STRING)
	@Column(name = "previous_status", length = 16)
	private FoodRequestStatus previousStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "new_status", nullable = false, length = 16)
	private FoodRequestStatus newStatus;

	@Column(length = 500)
	private String reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected FoodRequestEvent() {
	}

	public FoodRequestEvent(
			FoodRequest request,
			UUID actorUserId,
			String action,
			FoodRequestStatus previousStatus,
			FoodRequestStatus newStatus,
			String reason,
			Instant occurredAt) {
		this.request = request;
		this.actorUserId = actorUserId;
		this.action = action;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.reason = reason;
		this.occurredAt = occurredAt;
	}
}
