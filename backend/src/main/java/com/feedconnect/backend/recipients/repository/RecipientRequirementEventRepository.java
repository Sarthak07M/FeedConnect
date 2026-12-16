package com.feedconnect.backend.recipients.repository;

import java.util.UUID;

import com.feedconnect.backend.recipients.entity.RecipientRequirementEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientRequirementEventRepository
		extends JpaRepository<RecipientRequirementEvent, UUID> {
}
