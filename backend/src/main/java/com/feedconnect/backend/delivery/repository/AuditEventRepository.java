package com.feedconnect.backend.delivery.repository;

import java.util.UUID;

import com.feedconnect.backend.delivery.entity.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
}
