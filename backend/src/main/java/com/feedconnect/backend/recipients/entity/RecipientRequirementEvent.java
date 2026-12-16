package com.feedconnect.backend.recipients.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "recipient_requirement_events", schema = "feedconnect")
public class RecipientRequirementEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "requirement_id", nullable = false)
	private RecipientRequirement requirement;

	@Column(name = "actor_user_id", nullable = false)
	private UUID actorUserId;

	@Column(nullable = false, length = 16)
	private String action;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected RecipientRequirementEvent() {
	}

	public RecipientRequirementEvent(
			RecipientRequirement requirement,
			UUID actorUserId,
			String action,
			Instant occurredAt) {
		this.requirement = requirement;
		this.actorUserId = actorUserId;
		this.action = action;
		this.occurredAt = occurredAt;
	}
}
