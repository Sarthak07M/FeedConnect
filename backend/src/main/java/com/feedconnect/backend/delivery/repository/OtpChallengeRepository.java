package com.feedconnect.backend.delivery.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.OtpPurpose;
import com.feedconnect.backend.delivery.entity.OtpChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select challenge from OtpChallenge challenge
			where challenge.assignmentId = :assignmentId
			and challenge.purpose = :purpose
			and challenge.status = com.feedconnect.backend.delivery.domain.OtpChallengeStatus.ACTIVE
			""")
	Optional<OtpChallenge> findActiveForUpdate(
			@Param("assignmentId") UUID assignmentId,
			@Param("purpose") OtpPurpose purpose);

	long countByAssignmentIdAndPurposeAndCreatedAtAfter(
			UUID assignmentId,
			OtpPurpose purpose,
			Instant createdAfter);
}
