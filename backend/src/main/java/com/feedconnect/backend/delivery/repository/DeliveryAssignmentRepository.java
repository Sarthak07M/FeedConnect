package com.feedconnect.backend.delivery.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.delivery.entity.DeliveryAssignment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryAssignmentRepository extends JpaRepository<DeliveryAssignment, UUID> {

	Optional<DeliveryAssignment> findByAllocation_Id(UUID allocationId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select assignment from DeliveryAssignment assignment where assignment.id = :id")
	Optional<DeliveryAssignment> findByIdForUpdate(@Param("id") UUID id);

	@Query("select assignment.allocation.listingId from DeliveryAssignment assignment where assignment.id = :id")
	Optional<UUID> findListingIdById(@Param("id") UUID id);

	@Query("select assignment.allocation.id from DeliveryAssignment assignment where assignment.id = :id")
	Optional<UUID> findAllocationIdById(@Param("id") UUID id);

	Page<DeliveryAssignment> findByPartnerIdOrderByUpdatedAtDesc(UUID partnerId, Pageable pageable);

	@Query(
			value = """
					select assignment.* from feedconnect.delivery_assignments assignment
					join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
					join feedconnect.food_listings listing on listing.id = allocation.listing_id
					where assignment.status = 'OPEN'
					and allocation.status = 'RESERVED'
					and listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED', 'ALLOCATED')
					and listing.pickup_deadline > :now
					order by listing.pickup_deadline, assignment.id
					""",
			countQuery = """
					select count(*) from feedconnect.delivery_assignments assignment
					join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
					join feedconnect.food_listings listing on listing.id = allocation.listing_id
					where assignment.status = 'OPEN'
					and allocation.status = 'RESERVED'
					and listing.status in ('ACTIVE', 'PARTIALLY_ALLOCATED', 'ALLOCATED')
					and listing.pickup_deadline > :now
					""",
			nativeQuery = true)
	Page<DeliveryAssignment> findOpenAssignments(@Param("now") Instant now, Pageable pageable);

	@Query(
			value = """
					select assignment.* from feedconnect.delivery_assignments assignment
					join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
					join feedconnect.food_listings listing on listing.id = allocation.listing_id
					where (:status = '' or assignment.status = :status)
					and (:search = '' or cast(assignment.id as text) = :search
						or cast(allocation.listing_id as text) = :search
						or cast(assignment.partner_id as text) = :search
						or lower(listing.title) like :searchPrefix)
					order by assignment.updated_at desc, assignment.id
					""",
			countQuery = """
					select count(*) from feedconnect.delivery_assignments assignment
					join feedconnect.food_allocations allocation on allocation.id = assignment.allocation_id
					join feedconnect.food_listings listing on listing.id = allocation.listing_id
					where (:status = '' or assignment.status = :status)
					and (:search = '' or cast(assignment.id as text) = :search
						or cast(allocation.listing_id as text) = :search
						or cast(assignment.partner_id as text) = :search
						or lower(listing.title) like :searchPrefix)
					""",
			nativeQuery = true)
	Page<DeliveryAssignment> findAllForAdmin(
			@Param("status") String status,
			@Param("search") String search,
			@Param("searchPrefix") String searchPrefix,
			Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select assignment from DeliveryAssignment assignment
			where assignment.allocation.id = :allocationId
			""")
	Optional<DeliveryAssignment> findByAllocationIdForUpdate(@Param("allocationId") UUID allocationId);

	boolean existsByPartnerIdAndStatusIn(
			UUID partnerId,
			Collection<DeliveryAssignmentStatus> statuses);

	List<DeliveryAssignment> findByStatusIn(Collection<DeliveryAssignmentStatus> statuses);
}
