package com.feedconnect.backend.delivery.dto;

import java.util.List;

public record DeliveryAssignmentPage(
		List<DeliveryAssignmentResponse> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean last) {
}
