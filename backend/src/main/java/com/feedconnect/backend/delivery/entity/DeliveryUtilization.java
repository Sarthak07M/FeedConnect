package com.feedconnect.backend.delivery.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.FoodUtilizationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "delivery_utilizations", schema = "feedconnect")
public class DeliveryUtilization {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "assignment_id", nullable = false, updatable = false, unique = true)
	private UUID assignmentId;

	@Column(name = "recipient_id", nullable = false, updatable = false)
	private UUID recipientId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private FoodUtilizationStatus status;

	@Column(name = "quantity_received", nullable = false, precision = 12, scale = 3)
	private BigDecimal quantityReceived;

	@Column(name = "quantity_utilized", nullable = false, precision = 12, scale = 3)
	private BigDecimal quantityUtilized;

	@Column(length = 500)
	private String notes;

	@Column(name = "reported_at", nullable = false, updatable = false)
	private Instant reportedAt;

	protected DeliveryUtilization() {
	}

	public DeliveryUtilization(
			UUID assignmentId,
			UUID recipientId,
			FoodUtilizationStatus status,
			BigDecimal quantityReceived,
			BigDecimal quantityUtilized,
			String notes,
			Instant reportedAt) {
		this.assignmentId = assignmentId;
		this.recipientId = recipientId;
		this.status = status;
		this.quantityReceived = quantityReceived;
		this.quantityUtilized = quantityUtilized;
		this.notes = notes;
		this.reportedAt = reportedAt;
	}

	public UUID getId() {
		return id;
	}

	public UUID getAssignmentId() {
		return assignmentId;
	}

	public UUID getRecipientId() {
		return recipientId;
	}

	public FoodUtilizationStatus getStatus() {
		return status;
	}

	public BigDecimal getQuantityReceived() {
		return quantityReceived;
	}

	public BigDecimal getQuantityUtilized() {
		return quantityUtilized;
	}

	public String getNotes() {
		return notes;
	}

	public Instant getReportedAt() {
		return reportedAt;
	}
}
