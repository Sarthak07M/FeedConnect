package com.feedconnect.backend.admin.dto;

import java.util.List;

public record AdminPage<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
