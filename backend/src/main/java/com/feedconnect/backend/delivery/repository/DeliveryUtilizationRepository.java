package com.feedconnect.backend.delivery.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.delivery.entity.DeliveryUtilization;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryUtilizationRepository extends JpaRepository<DeliveryUtilization, UUID> {

	Optional<DeliveryUtilization> findByAssignmentId(UUID assignmentId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select utilization from DeliveryUtilization utilization where utilization.assignmentId = :assignmentId")
	Optional<DeliveryUtilization> findByAssignmentIdForUpdate(@Param("assignmentId") UUID assignmentId);
}
