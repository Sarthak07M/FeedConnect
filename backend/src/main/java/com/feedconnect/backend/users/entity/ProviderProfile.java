package com.feedconnect.backend.users.entity;

import java.util.UUID;

import com.feedconnect.backend.users.domain.ProviderType;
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
@Table(name = "provider_profiles", schema = "feedconnect")
public class ProviderProfile {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "organization_name", length = 150)
	private String organizationName;

	@Enumerated(EnumType.STRING)
	@Column(name = "provider_type", length = 32)
	private ProviderType providerType;

	protected ProviderProfile() {
	}

	public ProviderProfile(User user) {
		this.user = user;
	}

	public boolean hasSameDetails(String organizationName, ProviderType providerType) {
		return java.util.Objects.equals(this.organizationName, organizationName)
				&& this.providerType == providerType;
	}

	public void updateDetails(String organizationName, ProviderType providerType) {
		this.organizationName = organizationName;
		this.providerType = providerType;
	}

	public UUID getUserId() {
		return userId;
	}

	public String getOrganizationName() {
		return organizationName;
	}

	public ProviderType getProviderType() {
		return providerType;
	}
}
