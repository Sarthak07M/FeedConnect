package com.feedconnect.backend.admin.controller;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.admin.dto.AdminAllocationRow;
import com.feedconnect.backend.admin.dto.AdminAuditEventRow;
import com.feedconnect.backend.admin.dto.AdminDashboardSummary;
import com.feedconnect.backend.admin.dto.AdminFoodListingRow;
import com.feedconnect.backend.admin.dto.AdminPage;
import com.feedconnect.backend.admin.service.AdminDashboardService;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminDashboardController {

	private final AdminDashboardService adminDashboardService;

	public AdminDashboardController(AdminDashboardService adminDashboardService) {
		this.adminDashboardService = adminDashboardService;
	}

	@GetMapping("/dashboard")
	AdminDashboardSummary summary(@AuthenticationPrincipal Jwt jwt) {
		return adminDashboardService.summary(userId(jwt));
	}

	@GetMapping("/food-listings")
	AdminPage<AdminFoodListingRow> foodListings(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) FoodListingStatus status,
			@RequestParam(required = false) String search) {
		return adminDashboardService.foodListings(userId(jwt), page, size, status, search);
	}

	@GetMapping("/allocations")
	AdminPage<AdminAllocationRow> allocations(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) FoodAllocationStatus status,
			@RequestParam(required = false) String search) {
		return adminDashboardService.allocations(userId(jwt), page, size, status, search);
	}

	@GetMapping("/audit-events")
	AdminPage<AdminAuditEventRow> auditEvents(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) String aggregateType,
			@RequestParam(required = false) String action,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
		return adminDashboardService.auditEvents(
				userId(jwt), page, size, aggregateType, action, from, to);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
