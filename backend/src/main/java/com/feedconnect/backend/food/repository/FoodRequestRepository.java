package com.feedconnect.backend.food.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodRequestStatus;
import com.feedconnect.backend.food.entity.FoodRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FoodRequestRepository extends JpaRepository<FoodRequest, UUID> {

	Page<FoodRequest> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

	@Query("select request.listingId from FoodRequest request where request.id = :id")
	java.util.Optional<UUID> findListingIdById(@Param("id") UUID id);

	@Query("select request.requirementId from FoodRequest request where request.id = :id")
	java.util.Optional<UUID> findRequirementIdById(@Param("id") UUID id);

	@Query("select request.recipientId from FoodRequest request where request.id = :id")
	java.util.Optional<UUID> findRecipientIdById(@Param("id") UUID id);

	@Query(
			value = """
					select request.* from feedconnect.food_requests request
					join feedconnect.food_listings listing on listing.id = request.listing_id
					where listing.provider_id = :providerId
					order by request.created_at desc, request.id
					""",
			countQuery = """
					select count(*) from feedconnect.food_requests request
					join feedconnect.food_listings listing on listing.id = request.listing_id
					where listing.provider_id = :providerId
					""",
			nativeQuery = true)
	Page<FoodRequest> findByProviderId(@Param("providerId") UUID providerId, Pageable pageable);

	boolean existsByListingIdAndRecipientIdAndStatusIn(
			UUID listingId,
			UUID recipientId,
			Collection<FoodRequestStatus> statuses);

	boolean existsByRequirementId(UUID requirementId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select request from FoodRequest request where request.id = :id")
	java.util.Optional<FoodRequest> findByIdForUpdate(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select request from FoodRequest request
			where request.listingId = :listingId
			and request.status in :statuses
			order by request.id
			""")
	List<FoodRequest> findByListingIdAndStatusInForUpdate(
			@Param("listingId") UUID listingId,
			@Param("statuses") Collection<FoodRequestStatus> statuses);
}
