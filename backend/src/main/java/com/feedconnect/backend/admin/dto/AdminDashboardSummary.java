package com.feedconnect.backend.admin.dto;

import java.util.List;

public record AdminDashboardSummary(
		long activeUsers,
		long pendingProfiles,
		long activeListings,
		long expiredListings,
		long reservedAllocations,
		long openDeliveries,
		long inProgressDeliveries,
		List<AdminQuantityMetric> quantities) {
}
