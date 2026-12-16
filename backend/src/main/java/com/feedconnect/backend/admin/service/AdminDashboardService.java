package com.feedconnect.backend.admin.service;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.feedconnect.backend.admin.dto.AdminAllocationRow;
import com.feedconnect.backend.admin.dto.AdminAuditEventRow;
import com.feedconnect.backend.admin.dto.AdminDashboardSummary;
import com.feedconnect.backend.admin.dto.AdminFoodListingRow;
import com.feedconnect.backend.admin.dto.AdminPage;
import com.feedconnect.backend.admin.repository.AdminDashboardRepository;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.food.domain.FoodAllocationStatus;
import com.feedconnect.backend.food.domain.FoodListingStatus;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDashboardService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Pattern SEARCH_PATTERN = Pattern.compile("^[\\p{L}\\p{N} ._-]{1,100}$");

	private final AdminDashboardRepository adminDashboardRepository;
	private final UserRepository userRepository;

	public AdminDashboardService(
			AdminDashboardRepository adminDashboardRepository,
			UserRepository userRepository) {
		this.adminDashboardRepository = adminDashboardRepository;
		this.userRepository = userRepository;
	}

	@Transactional(readOnly = true)
	public AdminDashboardSummary summary(UUID adminId) {
		requireAdmin(adminId);
		return adminDashboardRepository.summary();
	}

	@Transactional(readOnly = true)
	public AdminPage<AdminFoodListingRow> foodListings(
			UUID adminId,
			int page,
			int size,
			FoodListingStatus status,
			String search) {
		requireAdmin(adminId);
		validatePage(page, size);
		String normalized = normalizeSearch(search);
		return response(adminDashboardRepository.foodListings(
				status == null ? "" : status.name(),
				normalized,
				searchPrefix(normalized),
				page,
				size));
	}

	@Transactional(readOnly = true)
	public AdminPage<AdminAllocationRow> allocations(
			UUID adminId,
			int page,
			int size,
			FoodAllocationStatus status,
			String search) {
		requireAdmin(adminId);
		validatePage(page, size);
		String normalized = normalizeSearch(search);
		return response(adminDashboardRepository.allocations(
				status == null ? "" : status.name(),
				normalized,
				searchPrefix(normalized),
				page,
				size));
	}

	@Transactional(readOnly = true)
	public AdminPage<AdminAuditEventRow> auditEvents(
			UUID adminId,
			int page,
			int size,
			String aggregateType,
			String action,
			Instant from,
			Instant to) {
		requireAdmin(adminId);
		validatePage(page, size);
		if (from != null && to != null && !from.isBefore(to)) {
			throw badRequest("invalid_audit_time_range", "The from time must be earlier than the to time.");
		}
		return response(adminDashboardRepository.auditEvents(
				normalizeFilter(aggregateType, 32, "aggregate type").toUpperCase(Locale.ROOT),
				normalizeFilter(action, 32, "action").toUpperCase(Locale.ROOT),
				from,
				to,
				page,
				size));
	}

	private String normalizeSearch(String search) {
		if (search == null || search.isBlank()) {
			return "";
		}
		String normalized = search.trim();
		if (!SEARCH_PATTERN.matcher(normalized).matches()) {
			throw badRequest("invalid_search", "Search must be 1 to 100 letters, digits, spaces, dots, underscores, or hyphens.");
		}
		return normalized.toLowerCase(Locale.ROOT);
	}

	private String normalizeFilter(String value, int maxLength, String label) {
		if (value == null || value.isBlank()) {
			return "";
		}
		String normalized = value.trim();
		if (normalized.length() > maxLength) {
			throw badRequest("invalid_filter", "The " + label + " filter is too long.");
		}
		return normalized;
	}

	private String searchPrefix(String search) {
		return search.isEmpty() ? "" : search + "%";
	}

	private void validatePage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw badRequest("invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
	}

	private void requireAdmin(UUID adminId) {
		User admin = userRepository.findById(adminId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(() -> new ApiException(
						HttpStatus.UNAUTHORIZED,
						"unauthorized",
						"Authentication is required or invalid."));
		if (admin.getRole() != UserRole.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "forbidden", "Administrator access is required.");
		}
	}

	private <T> AdminPage<T> response(Page<T> page) {
		return new AdminPage<>(
				page.getContent(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.isLast());
	}

	private ApiException badRequest(String code, String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, code, message);
	}
}
