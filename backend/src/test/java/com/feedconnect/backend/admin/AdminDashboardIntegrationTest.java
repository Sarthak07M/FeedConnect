package com.feedconnect.backend.admin;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.feedconnect.backend.auth.service.JwtTokenService;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("development")
@TestPropertySource(properties = {
		"feedconnect.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"feedconnect.otp.hmac-secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@Transactional
class AdminDashboardIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void dashboardGroupsQuantitiesAndAdminListsCanBeFiltered() throws Exception {
		Fixture fixture = createFixture();
		String quantityUnit = fixture.quantityUnit();
		long activeUsers = jdbcTemplate.queryForObject(
				"select count(*) from feedconnect.users where status = 'ACTIVE'", Long.class);
		long activeListings = jdbcTemplate.queryForObject(
				"select count(*) from feedconnect.food_listings where status in ('ACTIVE', 'PARTIALLY_ALLOCATED')",
				Long.class);
		long expiredListings = jdbcTemplate.queryForObject(
				"select count(*) from feedconnect.food_listings where status = 'EXPIRED'", Long.class);

		String dashboard = mockMvc.perform(get("/api/v1/admin/dashboard")
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertEquals(activeUsers, ((Number) JsonPath.read(dashboard, "$.activeUsers")).longValue());
		assertEquals(activeListings, ((Number) JsonPath.read(dashboard, "$.activeListings")).longValue());
		assertEquals(expiredListings, ((Number) JsonPath.read(dashboard, "$.expiredListings")).longValue());
		List<Map<String, Object>> quantities = JsonPath.read(dashboard, "$.quantities");
		Map<String, Object> quantity = quantities.stream()
				.filter(metric -> quantityUnit.equals(metric.get("unit")))
				.findFirst()
				.orElseThrow();
		assertDecimal("1.0", quantity.get("donated"));
		assertDecimal("0.75", quantity.get("delivered"));
		assertDecimal("0.5", quantity.get("utilized"));
		assertDecimal("2.5", quantity.get("expired"));

		mockMvc.perform(get("/api/v1/admin/food-listings")
						.param("status", "ALLOCATED")
						.param("search", fixture.searchText())
						.param("size", "1")
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].title").value(fixture.listingTitle()))
				.andExpect(jsonPath("$.content[0].ingredients").doesNotExist());

		mockMvc.perform(get("/api/v1/admin/allocations")
						.param("status", "DELIVERED")
						.param("search", fixture.searchText())
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].quantityReserved").value(1.0));

		mockMvc.perform(get("/api/v1/admin/delivery-assignments")
						.param("status", "DELIVERED")
						.param("search", fixture.searchText())
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].status").value("DELIVERED"))
				.andExpect(jsonPath("$.content[0].pickupAddress").doesNotExist());

		mockMvc.perform(get("/api/v1/admin/audit-events")
						.param("aggregateType", "DELIVERY_ASSIGNMENT")
						.param("action", fixture.auditAction())
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].aggregateId").value(fixture.assignmentId().toString()));
	}

	@Test
	void dashboardAndMonitoringEndpointsRequireAnAdministrator() throws Exception {
		Fixture fixture = createFixture();
		String dashboard = "/api/v1/admin/dashboard";

		mockMvc.perform(get(dashboard))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get(dashboard)
						.header("Authorization", bearer(fixture.providerToken())))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/food-listings")
						.param("size", "51")
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/v1/admin/food-listings")
						.param("search", "%")
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/v1/admin/audit-events")
						.param("from", "2026-01-02T00:00:00Z")
						.param("to", "2026-01-01T00:00:00Z")
						.header("Authorization", bearer(fixture.adminToken())))
				.andExpect(status().isBadRequest());
	}

	private Fixture createFixture() {
		User admin = createUser("admin", UserRole.ADMIN);
		User provider = createUser("provider", UserRole.FOOD_PROVIDER);
		User recipient = createUser("recipient", UserRole.ANIMAL_NGO);
		User partner = createUser("partner", UserRole.DELIVERY_PARTNER);
		String quantityUnit = "p11-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		String searchText = "p11-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
		String auditAction = ("P11_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12))
				.toUpperCase(Locale.ROOT);
		String listingTitle = searchText + " delivered listing";

		Instant now = Instant.now();
		UUID deliveredListing = insertListing(
				provider,
				listingTitle,
				"ALLOCATED",
				new BigDecimal("2.000"),
				BigDecimal.ZERO,
				quantityUnit,
				now);
		UUID expiredListing = insertListing(
				provider,
				"Phase 11 expired listing",
				"EXPIRED",
				new BigDecimal("3.000"),
				new BigDecimal("2.500"),
				quantityUnit,
				now);
		insertListing(
				provider,
				"Phase 11 active listing",
				"ACTIVE",
				new BigDecimal("1.000"),
				new BigDecimal("1.000"),
				quantityUnit,
				now);

		UUID requirementId = UUID.randomUUID();
		jdbcTemplate.update("""
				insert into feedconnect.recipient_requirements
					(id, recipient_user_id, animal_category, food_requirement, capacity, capacity_unit,
					available, created_at, updated_at)
				values (?, ?, 'test-animal', 'test-food', 2, 'kg', true, ?, ?)
				""", requirementId, recipient.getId(), Timestamp.from(now), Timestamp.from(now));

		UUID requestId = UUID.randomUUID();
		jdbcTemplate.update("""
				insert into feedconnect.food_requests
					(id, listing_id, recipient_id, requirement_id, requested_quantity, quantity_unit,
					status, accepted_at, decided_by, created_at, updated_at)
				values (?, ?, ?, ?, 1, 'kg', 'ACCEPTED', ?, ?, ?, ?)
				""", requestId, deliveredListing, recipient.getId(), requirementId,
				Timestamp.from(now), provider.getId(), Timestamp.from(now), Timestamp.from(now));

		UUID allocationId = UUID.randomUUID();
		jdbcTemplate.update("""
				insert into feedconnect.food_allocations
					(id, request_id, listing_id, recipient_id, requirement_id, quantity_reserved,
					status, created_at, updated_at)
				values (?, ?, ?, ?, ?, 1, 'DELIVERED', ?, ?)
				""", allocationId, requestId, deliveredListing, recipient.getId(), requirementId,
				Timestamp.from(now), Timestamp.from(now));

		UUID assignmentId = UUID.randomUUID();
		jdbcTemplate.update("""
				insert into feedconnect.delivery_assignments
					(id, allocation_id, partner_id, status, assigned_at, picked_up_at, delivered_at,
					delivery_confirmed_by, quantity_delivered, created_at, updated_at)
				values (?, ?, ?, 'DELIVERED', ?, ?, ?, ?, 0.75, ?, ?)
				""", assignmentId, allocationId, partner.getId(),
				Timestamp.from(now), Timestamp.from(now), Timestamp.from(now), recipient.getId(),
				Timestamp.from(now), Timestamp.from(now));

		jdbcTemplate.update("""
				insert into feedconnect.delivery_utilizations
					(id, assignment_id, recipient_id, status, quantity_received, quantity_utilized,
					notes, reported_at)
				values (?, ?, ?, 'PARTIALLY_UTILIZED', 0.75, 0.5, 'test fixture', ?)
				""", UUID.randomUUID(), assignmentId, recipient.getId(), Timestamp.from(now));

		jdbcTemplate.update("""
				insert into feedconnect.audit_events
					(id, actor_user_id, aggregate_type, aggregate_id, action, previous_status, new_status, occurred_at)
					values (?, ?, 'DELIVERY_ASSIGNMENT', ?, ?, 'PICKED_UP', 'DELIVERED', ?)
					""", UUID.randomUUID(), partner.getId(), assignmentId, auditAction, Timestamp.from(now));

		return new Fixture(
				token(admin),
				token(provider),
				assignmentId,
				quantityUnit,
				searchText,
				listingTitle,
				auditAction);
	}

	private UUID insertListing(
			User provider,
			String title,
			String status,
			BigDecimal total,
			BigDecimal remaining,
			String quantityUnit,
			Instant now) {
		UUID id = UUID.randomUUID();
		jdbcTemplate.update("""
				insert into feedconnect.food_listings
					(id, provider_id, title, ingredients, quantity_total, quantity_remaining, quantity_unit,
					prepared_at, storage_conditions, pickup_deadline, pickup_address, pickup_city,
					pickup_latitude, pickup_longitude, ingredients_disclosed, storage_details_disclosed,
					status, eligibility_status, created_at, updated_at)
				values (?, ?, ?, 'test fixture', ?, ?, ?, ?, 'test fixture', ?, 'test address',
					'Test City', 12.5, 13.5, true, true, ?, 'PROVISIONAL_ELIGIBLE', ?, ?)
				""", id, provider.getId(), title, total, remaining, quantityUnit,
				Timestamp.from(now.minusSeconds(3600)), Timestamp.from(now.plusSeconds(3600)),
				status, Timestamp.from(now), Timestamp.from(now));
		return id;
	}

	private User createUser(String label, UserRole role) {
		User user = new User(
				"phase11-" + label + "-" + UUID.randomUUID() + "@example.test",
				passwordEncoder.encode("test-password-phase11"),
				role);
		return userRepository.saveAndFlush(user);
	}

	private String token(User user) {
		return jwtTokenService.issueTokens(user).accessToken();
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private void assertDecimal(String expected, Object actual) {
		assertEquals(0, new BigDecimal(actual.toString()).compareTo(new BigDecimal(expected)));
	}

	private record Fixture(
			String adminToken,
			String providerToken,
			UUID assignmentId,
			String quantityUnit,
			String searchText,
			String listingTitle,
			String auditAction) {
	}
}
