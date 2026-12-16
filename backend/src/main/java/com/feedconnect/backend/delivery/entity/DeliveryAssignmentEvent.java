package com.feedconnect.backend.delivery.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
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
@Table(name = "delivery_assignment_events", schema = "feedconnect")
public class DeliveryAssignmentEvent {

	@Id
	@UuidGenerator
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "assignment_id", nullable = false)
	private DeliveryAssignment assignment;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(nullable = false, length = 16)
	private String action;

	@Enumerated(EnumType.STRING)
	@Column(name = "previous_status", length = 16)
	private DeliveryAssignmentStatus previousStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "new_status", nullable = false, length = 16)
	private DeliveryAssignmentStatus newStatus;

	@Column(length = 500)
	private String reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected DeliveryAssignmentEvent() {
	}

	public DeliveryAssignmentEvent(
			DeliveryAssignment assignment,
			UUID actorUserId,
			String action,
			DeliveryAssignmentStatus previousStatus,
			DeliveryAssignmentStatus newStatus,
			String reason,
			Instant occurredAt) {
		this.assignment = assignment;
		this.actorUserId = actorUserId;
		this.action = action;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.reason = reason;
		this.occurredAt = occurredAt;
	}
}
