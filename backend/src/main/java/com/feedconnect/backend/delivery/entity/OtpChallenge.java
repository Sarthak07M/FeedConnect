package com.feedconnect.backend.delivery.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.OtpChallengeStatus;
import com.feedconnect.backend.delivery.domain.OtpPurpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "otp_challenges", schema = "feedconnect")
public class OtpChallenge {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "assignment_id", nullable = false, updatable = false)
	private UUID assignmentId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private OtpPurpose purpose;

	@Column(name = "code_digest", nullable = false, length = 64)
	private String codeDigest;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private OtpChallengeStatus status;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "issued_by", nullable = false, updatable = false)
	private UUID issuedBy;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	@Column(name = "consumed_at")
	private Instant consumedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected OtpChallenge() {
	}

	public OtpChallenge(
			UUID assignmentId,
			OtpPurpose purpose,
			String codeDigest,
			UUID issuedBy,
			Instant expiresAt,
			Instant now) {
		this.assignmentId = assignmentId;
		this.purpose = purpose;
		this.codeDigest = codeDigest;
		this.issuedBy = issuedBy;
		this.expiresAt = expiresAt;
		status = OtpChallengeStatus.ACTIVE;
		createdAt = now;
		updatedAt = now;
	}

	public void recordFailedAttempt(Instant now) {
		attemptCount++;
		if (attemptCount >= 5) {
			status = OtpChallengeStatus.LOCKED;
		}
		updatedAt = now;
	}

	public void expire(Instant now) {
		status = OtpChallengeStatus.EXPIRED;
		updatedAt = now;
	}

	public void consume(Instant now) {
		status = OtpChallengeStatus.CONSUMED;
		consumedAt = now;
		updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getAssignmentId() {
		return assignmentId;
	}

	public OtpPurpose getPurpose() {
		return purpose;
	}

	public String getCodeDigest() {
		return codeDigest;
	}

	public OtpChallengeStatus getStatus() {
		return status;
	}

	public int getAttemptCount() {
		return attemptCount;
	}

	public UUID getIssuedBy() {
		return issuedBy;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getConsumedAt() {
		return consumedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
