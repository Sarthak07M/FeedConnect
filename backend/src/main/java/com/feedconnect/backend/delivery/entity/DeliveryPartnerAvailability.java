package com.feedconnect.backend.delivery.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "delivery_partner_availability", schema = "feedconnect")
public class DeliveryPartnerAvailability {

	@Id
	@Column(name = "partner_id")
	private UUID partnerId;

	@Column(nullable = false)
	private boolean available;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected DeliveryPartnerAvailability() {
	}

	public DeliveryPartnerAvailability(UUID partnerId, boolean available, Instant updatedAt) {
		this.partnerId = partnerId;
		this.available = available;
		this.updatedAt = updatedAt;
	}

	public void setAvailable(boolean available, Instant now) {
		this.available = available;
		updatedAt = now;
	}

	public UUID getPartnerId() {
		return partnerId;
	}

	public boolean isAvailable() {
		return available;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
