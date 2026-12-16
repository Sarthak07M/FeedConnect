package com.feedconnect.backend.users.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "profile_verification_events", schema = "feedconnect")
public class ProfileVerificationEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;

	@Column(name = "actor_user_id", nullable = false, updatable = false)
	private UUID actorUserId;

	@Column(name = "previous_status", nullable = false, length = 20, updatable = false)
	private String previousStatus;

	@Column(name = "new_status", nullable = false, length = 20, updatable = false)
	private String newStatus;

	@Column(length = 500, updatable = false)
	private String reason;

	@Column(name = "occurred_at", nullable = false, updatable = false)
	private Instant occurredAt;

	protected ProfileVerificationEvent() {
	}

	public ProfileVerificationEvent(
			UUID userId,
			UUID actorUserId,
			String previousStatus,
			String newStatus,
			String reason,
			Instant occurredAt) {
		this.userId = userId;
		this.actorUserId = actorUserId;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.reason = reason;
		this.occurredAt = occurredAt;
	}
}
