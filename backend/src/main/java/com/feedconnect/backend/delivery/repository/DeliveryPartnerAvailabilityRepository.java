package com.feedconnect.backend.delivery.repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.delivery.entity.DeliveryPartnerAvailability;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryPartnerAvailabilityRepository
		extends JpaRepository<DeliveryPartnerAvailability, UUID> {

	@Query(value = """
			select availability.partner_id
			from feedconnect.delivery_partner_availability availability
			join feedconnect.users account on account.id = availability.partner_id
			join feedconnect.user_profiles profile on profile.user_id = account.id
			where availability.available = true
			and account.status = 'ACTIVE'
			and profile.verification_status = 'VERIFIED'
			""", nativeQuery = true)
	List<UUID> findActiveVerifiedAvailablePartnerIds();

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select availability from DeliveryPartnerAvailability availability where availability.partnerId = :partnerId")
	Optional<DeliveryPartnerAvailability> findByPartnerIdForUpdate(@Param("partnerId") UUID partnerId);
}
