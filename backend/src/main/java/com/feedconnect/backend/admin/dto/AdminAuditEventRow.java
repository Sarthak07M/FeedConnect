package com.feedconnect.backend.admin.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminAuditEventRow(
		UUID id,
		UUID actorUserId,
		String aggregateType,
		UUID aggregateId,
		String action,
		String previousStatus,
		String newStatus,
		Instant occurredAt) {
}
