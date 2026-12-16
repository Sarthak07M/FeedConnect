package com.feedconnect.backend.delivery.repository;

import java.util.UUID;

import com.feedconnect.backend.delivery.entity.DeliveryAssignmentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryAssignmentEventRepository
		extends JpaRepository<DeliveryAssignmentEvent, UUID> {
}
