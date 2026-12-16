package com.feedconnect.backend.food.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodListingEventAction;
import com.feedconnect.backend.food.domain.FoodListingStatus;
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
@Table(name = "food_listing_events", schema = "feedconnect")
public class FoodListingEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "listing_id", nullable = false)
	private FoodListing listing;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private FoodListingEventAction action;

	@Enumerated(EnumType.STRING)
	@Column(name = "previous_status", length = 24)
	private FoodListingStatus previousStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "new_status", nullable = false, length = 24)
	private FoodListingStatus newStatus;

	@Column(length = 500)
	private String reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected FoodListingEvent() {
	}

	public FoodListingEvent(
			FoodListing listing,
			UUID actorUserId,
			FoodListingEventAction action,
			FoodListingStatus previousStatus,
			FoodListingStatus newStatus,
			String reason,
			Instant occurredAt) {
		this.listing = listing;
		this.actorUserId = actorUserId;
		this.action = action;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.reason = reason;
		this.occurredAt = occurredAt;
	}
}
