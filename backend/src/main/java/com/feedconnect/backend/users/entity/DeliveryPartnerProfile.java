package com.feedconnect.backend.users.entity;

import java.util.UUID;

import com.feedconnect.backend.users.domain.PartnerType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.MapsId;

@Entity
@Table(name = "delivery_partner_profiles", schema = "feedconnect")
public class DeliveryPartnerProfile {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(name = "partner_type", length = 16)
	private PartnerType partnerType;

	@Column(name = "transport_mode", length = 48)
	private String transportMode;

	@Column(length = 500)
	private String availability;

	protected DeliveryPartnerProfile() {
	}

	public DeliveryPartnerProfile(User user) {
		this.user = user;
	}

	public boolean hasSameDetails(PartnerType partnerType, String transportMode, String availability) {
		return this.partnerType == partnerType
				&& java.util.Objects.equals(this.transportMode, transportMode)
				&& java.util.Objects.equals(this.availability, availability);
	}

	public void updateDetails(PartnerType partnerType, String transportMode, String availability) {
		this.partnerType = partnerType;
		this.transportMode = transportMode;
		this.availability = availability;
	}

	public UUID getUserId() {
		return userId;
	}

	public PartnerType getPartnerType() {
		return partnerType;
	}

	public String getTransportMode() {
		return transportMode;
	}

	public String getAvailability() {
		return availability;
	}
}
