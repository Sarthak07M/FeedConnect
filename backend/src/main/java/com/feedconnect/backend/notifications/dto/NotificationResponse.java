package com.feedconnect.backend.notifications.dto;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.notifications.domain.NotificationType;

public record NotificationResponse(
		UUID id,
		NotificationType type,
		String title,
		String message,
		String resourceType,
		UUID resourceId,
		Instant createdAt,
		Instant readAt) {
}
