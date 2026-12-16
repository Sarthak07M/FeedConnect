package com.feedconnect.backend.users.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.users.entity.RecipientProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientProfileRepository extends JpaRepository<RecipientProfile, UUID> {

	Optional<RecipientProfile> findByUserId(UUID userId);
}
