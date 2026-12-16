package com.feedconnect.backend.notifications.dto;

import java.util.List;

public record NotificationPage(
		List<NotificationResponse> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
