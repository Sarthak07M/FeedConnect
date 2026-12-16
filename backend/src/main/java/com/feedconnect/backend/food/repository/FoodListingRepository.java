package com.feedconnect.backend.food.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.food.entity.FoodListing;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FoodListingRepository extends JpaRepository<FoodListing, UUID> {

	Page<FoodListing> findByProvider_IdOrderByCreatedAtDesc(UUID providerId, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select listing from FoodListing listing where listing.id = :id")
	Optional<FoodListing> findByIdForUpdate(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select listing from FoodListing listing
			where listing.pickupDeadline <= :now
			and listing.status in :statuses
			order by listing.pickupDeadline asc
			""")
	List<FoodListing> findDueForExpiration(
			@Param("now") Instant now,
			@Param("statuses") Set<FoodListingStatus> statuses,
			Pageable pageable);

	boolean existsByProvider_IdAndId(UUID providerId, UUID id);

	@Query(
			value = """
					select listing.* from feedconnect.food_listings listing
					where listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED')
					and listing.eligibility_status = 'PROVISIONAL_ELIGIBLE'
					and listing.pickup_deadline > :now
					and listing.quantity_remaining > 0
					and exists (
						select 1
						from feedconnect.recipient_requirements requirement
						join feedconnect.food_listing_suitability suitability
							on suitability.listing_id = listing.id
							and suitability.animal_category = requirement.animal_category
							and suitability.food_requirement = requirement.food_requirement
						where requirement.recipient_user_id = :recipientId
						and requirement.available = true
						and requirement.capacity_unit = listing.quantity_unit
						and requirement.capacity > coalesce((
							select sum(allocation.quantity_reserved)
							from feedconnect.food_allocations allocation
							where allocation.requirement_id = requirement.id
							and allocation.status = 'RESERVED'
						), 0)
					)
					and exists (
						select 1 from feedconnect.users provider
						join feedconnect.user_profiles provider_profile on provider_profile.user_id = provider.id
						where provider.id = listing.provider_id
						and provider.role = 'FOOD_PROVIDER'
						and provider.status = 'ACTIVE'
						and provider_profile.verification_status = 'VERIFIED'
					)
					and not exists (
						select 1 from feedconnect.food_requests existing_request
						where existing_request.listing_id = listing.id
						and existing_request.recipient_id = :recipientId
						and existing_request.status in ('REQUESTED', 'ACCEPTED')
					)
					order by 6371.0088 * acos(least(1.0, greatest(-1.0,
						sin(radians(:latitude)) * sin(radians(listing.pickup_latitude))
						+ cos(radians(:latitude)) * cos(radians(listing.pickup_latitude))
						* cos(radians(listing.pickup_longitude) - radians(:longitude))
					))) asc, listing.pickup_deadline asc, listing.id asc
					""",
			countQuery = """
					select count(*) from feedconnect.food_listings listing
					where listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED')
					and listing.eligibility_status = 'PROVISIONAL_ELIGIBLE'
					and listing.pickup_deadline > :now
					and listing.quantity_remaining > 0
					and exists (
						select 1
						from feedconnect.recipient_requirements requirement
						join feedconnect.food_listing_suitability suitability
							on suitability.listing_id = listing.id
							and suitability.animal_category = requirement.animal_category
							and suitability.food_requirement = requirement.food_requirement
						where requirement.recipient_user_id = :recipientId
						and requirement.available = true
						and requirement.capacity_unit = listing.quantity_unit
						and requirement.capacity > coalesce((
							select sum(allocation.quantity_reserved)
							from feedconnect.food_allocations allocation
							where allocation.requirement_id = requirement.id
							and allocation.status = 'RESERVED'
						), 0)
					)
					and exists (
						select 1 from feedconnect.users provider
						join feedconnect.user_profiles provider_profile on provider_profile.user_id = provider.id
						where provider.id = listing.provider_id
						and provider.role = 'FOOD_PROVIDER'
						and provider.status = 'ACTIVE'
						and provider_profile.verification_status = 'VERIFIED'
					)
					and not exists (
						select 1 from feedconnect.food_requests existing_request
						where existing_request.listing_id = listing.id
						and existing_request.recipient_id = :recipientId
						and existing_request.status in ('REQUESTED', 'ACCEPTED')
					)
					""",
			nativeQuery = true)
	Page<FoodListing> findDiscoverableForRecipient(
			@Param("recipientId") UUID recipientId,
			@Param("latitude") BigDecimal latitude,
			@Param("longitude") BigDecimal longitude,
			@Param("now") Instant now,
			Pageable pageable);
}
