package com.feedconnect.backend.users.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.users.entity.DeliveryPartnerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryPartnerProfileRepository extends JpaRepository<DeliveryPartnerProfile, UUID> {

	Optional<DeliveryPartnerProfile> findByUserId(UUID userId);
}
