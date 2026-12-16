package com.feedconnect.backend.delivery.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "audit_events", schema = "feedconnect")
public class AuditEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(name = "aggregate_type", nullable = false, length = 32)
	private String aggregateType;

	@Column(name = "aggregate_id", nullable = false)
	private UUID aggregateId;

	@Column(nullable = false, length = 32)
	private String action;

	@Column(name = "previous_status", length = 32)
	private String previousStatus;

	@Column(name = "new_status", length = 32)
	private String newStatus;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected AuditEvent() {
	}

	public AuditEvent(
			UUID actorUserId,
			String aggregateType,
			UUID aggregateId,
			String action,
			String previousStatus,
			String newStatus,
			Instant occurredAt) {
		this.actorUserId = actorUserId;
		this.aggregateType = aggregateType;
		this.aggregateId = aggregateId;
		this.action = action;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.occurredAt = occurredAt;
	}
}
