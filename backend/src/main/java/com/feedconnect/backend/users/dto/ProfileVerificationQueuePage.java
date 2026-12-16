package com.feedconnect.backend.users.dto;

import java.util.List;

public record ProfileVerificationQueuePage(
		List<ProfileVerificationQueueItem> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
