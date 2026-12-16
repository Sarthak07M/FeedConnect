package com.feedconnect.backend.food.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.entity.FoodAllocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FoodAllocationRepository extends JpaRepository<FoodAllocation, UUID> {

	Optional<FoodAllocation> findByRequestId(UUID requestId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select allocation from FoodAllocation allocation where allocation.id = :id")
	Optional<FoodAllocation> findByIdForUpdate(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select allocation from FoodAllocation allocation
			where allocation.listingId = :listingId
			and allocation.status = com.feedconnect.backend.food.domain.FoodAllocationStatus.RESERVED
			order by allocation.id
			""")
	List<FoodAllocation> findReservedByListingIdForUpdate(@Param("listingId") UUID listingId);

	@Query("""
			select coalesce(sum(allocation.quantityReserved), 0)
			from FoodAllocation allocation
			where allocation.requirementId = :requirementId
			and allocation.status = com.feedconnect.backend.food.domain.FoodAllocationStatus.RESERVED
			""")
	BigDecimal sumReservedByRequirementId(@Param("requirementId") UUID requirementId);

	boolean existsByListingIdAndStatusIn(
			UUID listingId,
			Collection<FoodAllocationStatus> statuses);
}
