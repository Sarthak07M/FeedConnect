package com.feedconnect.backend.users.repository;

import java.util.UUID;

import com.feedconnect.backend.users.entity.ProfileVerificationEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileVerificationEventRepository extends JpaRepository<ProfileVerificationEvent, UUID> {
}
