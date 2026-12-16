package com.feedconnect.backend.recipients.repository;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import com.feedconnect.backend.recipients.entity.RecipientRequirement;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipientRequirementRepository extends JpaRepository<RecipientRequirement, UUID> {

	List<RecipientRequirement> findByRecipientUserIdOrderByAnimalCategoryAscFoodRequirementAsc(UUID recipientUserId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select requirement from RecipientRequirement requirement
			where requirement.recipientUserId = :recipientUserId
			order by requirement.id
			""")
	List<RecipientRequirement> findByRecipientUserIdForUpdate(
			@Param("recipientUserId") UUID recipientUserId);

	Optional<RecipientRequirement> findByIdAndRecipientUserId(UUID id, UUID recipientUserId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select requirement from RecipientRequirement requirement where requirement.id = :id")
	Optional<RecipientRequirement> findByIdForUpdate(@Param("id") UUID id);

	@Query(
			value = """
					select requirement.recipient_user_id as recipient_id,
						requirement.id as requirement_id,
						requirement.animal_category as animal_category,
						requirement.food_requirement as food_requirement,
						requirement.capacity - coalesce((
							select sum(allocation.quantity_reserved)
							from feedconnect.food_allocations allocation
							where allocation.requirement_id = requirement.id
							and allocation.status = 'RESERVED'
						), 0) as capacity_remaining,
						requirement.capacity_unit as capacity_unit,
						6371.0088 * acos(least(1.0, greatest(-1.0,
							sin(radians(recipient_profile.latitude))
								* sin(radians(listing.pickup_latitude))
							+ cos(radians(recipient_profile.latitude))
								* cos(radians(listing.pickup_latitude))
								* cos(radians(listing.pickup_longitude)
									- radians(recipient_profile.longitude))
						))) as distance_km
					from feedconnect.food_listings listing
					join feedconnect.food_listing_suitability suitability
						on suitability.listing_id = listing.id
					join feedconnect.recipient_requirements requirement
						on requirement.animal_category = suitability.animal_category
						and requirement.food_requirement = suitability.food_requirement
					join feedconnect.users recipient
						on recipient.id = requirement.recipient_user_id
					join feedconnect.user_profiles recipient_profile
						on recipient_profile.user_id = recipient.id
					join feedconnect.users provider
						on provider.id = listing.provider_id
					join feedconnect.user_profiles provider_profile
						on provider_profile.user_id = provider.id
					where listing.id = :listingId
					and listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED')
					and listing.eligibility_status = 'PROVISIONAL_ELIGIBLE'
					and listing.pickup_deadline > :now
					and listing.quantity_remaining > 0
					and recipient.status = 'ACTIVE'
					and recipient.role in ('ANIMAL_NGO', 'INDIVIDUAL_FEEDER')
					and recipient_profile.verification_status = 'VERIFIED'
					and recipient_profile.latitude is not null
					and requirement.available = true
					and requirement.capacity_unit = listing.quantity_unit
					and requirement.capacity > coalesce((
						select sum(allocation.quantity_reserved)
						from feedconnect.food_allocations allocation
						where allocation.requirement_id = requirement.id
						and allocation.status = 'RESERVED'
					), 0)
					and not exists (
						select 1
						from feedconnect.food_requests existing_request
						where existing_request.listing_id = listing.id
						and existing_request.recipient_id = requirement.recipient_user_id
						and existing_request.status in ('REQUESTED', 'ACCEPTED')
					)
					and provider.status = 'ACTIVE'
					and provider.role = 'FOOD_PROVIDER'
					and provider_profile.verification_status = 'VERIFIED'
					order by distance_km asc, requirement.recipient_user_id asc, requirement.id asc
					""",
			countQuery = """
					select count(*)
					from feedconnect.food_listings listing
					join feedconnect.food_listing_suitability suitability
						on suitability.listing_id = listing.id
					join feedconnect.recipient_requirements requirement
						on requirement.animal_category = suitability.animal_category
						and requirement.food_requirement = suitability.food_requirement
					join feedconnect.users recipient
						on recipient.id = requirement.recipient_user_id
					join feedconnect.user_profiles recipient_profile
						on recipient_profile.user_id = recipient.id
					join feedconnect.users provider
						on provider.id = listing.provider_id
					join feedconnect.user_profiles provider_profile
						on provider_profile.user_id = provider.id
					where listing.id = :listingId
					and listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED')
					and listing.eligibility_status = 'PROVISIONAL_ELIGIBLE'
					and listing.pickup_deadline > :now
					and listing.quantity_remaining > 0
					and recipient.status = 'ACTIVE'
					and recipient.role in ('ANIMAL_NGO', 'INDIVIDUAL_FEEDER')
					and recipient_profile.verification_status = 'VERIFIED'
					and recipient_profile.latitude is not null
					and requirement.available = true
					and requirement.capacity_unit = listing.quantity_unit
					and requirement.capacity > coalesce((
						select sum(allocation.quantity_reserved)
						from feedconnect.food_allocations allocation
						where allocation.requirement_id = requirement.id
						and allocation.status = 'RESERVED'
					), 0)
					and not exists (
						select 1
						from feedconnect.food_requests existing_request
						where existing_request.listing_id = listing.id
						and existing_request.recipient_id = requirement.recipient_user_id
						and existing_request.status in ('REQUESTED', 'ACCEPTED')
					)
					and provider.status = 'ACTIVE'
					and provider.role = 'FOOD_PROVIDER'
					and provider_profile.verification_status = 'VERIFIED'
					""",
			nativeQuery = true)
	Page<FoodMatchCandidateProjection> findCandidatesForListing(
			@Param("listingId") UUID listingId,
			@Param("now") Instant now,
			Pageable pageable);
}
