package com.feedconnect.backend.users.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.users.entity.ProviderProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderProfileRepository extends JpaRepository<ProviderProfile, UUID> {

	Optional<ProviderProfile> findByUserId(UUID userId);
}
