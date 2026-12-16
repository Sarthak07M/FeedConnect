package com.feedconnect.backend.users.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.MapsId;

@Entity
@Table(name = "user_profiles", schema = "feedconnect")
public class UserProfile {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "contact_name", length = 120)
	private String contactName;

	@Column(name = "phone_number", length = 32)
	private String phoneNumber;

	@Column(name = "address_line1", length = 200)
	private String addressLine1;

	@Column(name = "address_line2", length = 200)
	private String addressLine2;

	@Column(length = 120)
	private String city;

	@Column(length = 120)
	private String region;

	@Column(name = "postal_code", length = 24)
	private String postalCode;

	@Column(name = "country_code", length = 2)
	private String countryCode;

	@Column(precision = 9, scale = 6)
	private BigDecimal latitude;

	@Column(precision = 9, scale = 6)
	private BigDecimal longitude;

	@Enumerated(EnumType.STRING)
	@Column(name = "verification_status", nullable = false, length = 20)
	private ProfileVerificationStatus verificationStatus = ProfileVerificationStatus.NOT_SUBMITTED;

	@Column(name = "verification_notes", length = 500)
	private String verificationNotes;

	@Column(name = "verified_by")
	private UUID verifiedBy;

	@Column(name = "verified_at")
	private Instant verifiedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected UserProfile() {
	}

	public UserProfile(User user) {
		this.user = user;
		createdAt = Instant.now();
		updatedAt = createdAt;
	}

	public boolean hasSameContactDetails(
			String contactName,
			String phoneNumber,
			String addressLine1,
			String addressLine2,
			String city,
			String region,
			String postalCode,
			String countryCode,
			BigDecimal latitude,
			BigDecimal longitude) {
		return java.util.Objects.equals(this.contactName, contactName)
				&& java.util.Objects.equals(this.phoneNumber, phoneNumber)
				&& java.util.Objects.equals(this.addressLine1, addressLine1)
				&& java.util.Objects.equals(this.addressLine2, addressLine2)
				&& java.util.Objects.equals(this.city, city)
				&& java.util.Objects.equals(this.region, region)
				&& java.util.Objects.equals(this.postalCode, postalCode)
				&& java.util.Objects.equals(this.countryCode, countryCode)
				&& sameNumber(this.latitude, latitude)
				&& sameNumber(this.longitude, longitude);
	}

	public void updateContactDetails(
			String contactName,
			String phoneNumber,
			String addressLine1,
			String addressLine2,
			String city,
			String region,
			String postalCode,
			String countryCode,
			BigDecimal latitude,
			BigDecimal longitude) {
		this.contactName = contactName;
		this.phoneNumber = phoneNumber;
		this.addressLine1 = addressLine1;
		this.addressLine2 = addressLine2;
		this.city = city;
		this.region = region;
		this.postalCode = postalCode;
		this.countryCode = countryCode;
		this.latitude = latitude;
		this.longitude = longitude;
		updatedAt = Instant.now();
	}

	public void updateVerification(
			ProfileVerificationStatus status,
			String notes,
			UUID verifiedBy,
			Instant verifiedAt) {
		verificationStatus = status;
		verificationNotes = notes;
		this.verifiedBy = verifiedBy;
		this.verifiedAt = verifiedAt;
		updatedAt = Instant.now();
	}

	@PrePersist
	void initializeTimestamps() {
		Instant now = Instant.now();
		createdAt = now;
		updatedAt = now;
	}

	private boolean sameNumber(BigDecimal left, BigDecimal right) {
		return left == null ? right == null : right != null && left.compareTo(right) == 0;
	}

	public UUID getUserId() {
		return userId;
	}

	public User getUser() {
		return user;
	}

	public String getContactName() {
		return contactName;
	}

	public String getPhoneNumber() {
		return phoneNumber;
	}

	public String getAddressLine1() {
		return addressLine1;
	}

	public String getAddressLine2() {
		return addressLine2;
	}

	public String getCity() {
		return city;
	}

	public String getRegion() {
		return region;
	}

	public String getPostalCode() {
		return postalCode;
	}

	public String getCountryCode() {
		return countryCode;
	}

	public BigDecimal getLatitude() {
		return latitude;
	}

	public BigDecimal getLongitude() {
		return longitude;
	}

	public ProfileVerificationStatus getVerificationStatus() {
		return verificationStatus;
	}

	public String getVerificationNotes() {
		return verificationNotes;
	}

	public UUID getVerifiedBy() {
		return verifiedBy;
	}

	public Instant getVerifiedAt() {
		return verifiedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
