package com.feedconnect.backend.food;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.feedconnect.backend.auth.service.JwtTokenService;
import com.feedconnect.backend.food.service.FoodListingService;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("development")
@TestPropertySource(properties = {
		"feedconnect.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"feedconnect.food.expiration-delay-ms=3600000"
})
class FoodAllocationIntegrationTest {

	private static final String TEST_USER_IDS =
			"SELECT id FROM feedconnect.users WHERE email LIKE 'phase6-%@example.org'";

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

	@Autowired
	private FoodListingService foodListingService;

	@BeforeEach
	void removeStaleTestAccounts() {
		cleanupTestData();
	}

	@AfterEach
	void removeTestAccounts() {
		cleanupTestData();
	}

	@Test
	void acceptanceRechecksStockAndCapacityAndProviderCanSeeDeterministicCandidates() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User recipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Recipient");
		String providerToken = accessToken(provider);
		String recipientToken = accessToken(recipient);
		String firstListingId = createPublishedListing(providerToken, 10);
		String secondListingId = createPublishedListing(providerToken, 10);
		String requirementId = saveRequirements(recipientToken, 5);

		mockMvc.perform(get("/api/v1/food-listings/" + firstListingId + "/matches")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].recipientId").value(recipient.getId().toString()))
				.andExpect(jsonPath("$.content[0].capacityRemaining").value(5));
		String firstRequestId = createRequest(recipientToken, firstListingId, requirementId, 4);
		String secondRequestId = createRequest(recipientToken, secondListingId, requirementId, 4);
		mockMvc.perform(post("/api/v1/food-requests/" + firstRequestId + "/accept")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/v1/food-requests/" + firstRequestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.allocationStatus").value("RESERVED"))
				.andExpect(jsonPath("$.quantityReserved").value(4));
		mockMvc.perform(post("/api/v1/food-requests/" + firstRequestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allocationStatus").value("RESERVED"));

		mockMvc.perform(get("/api/v1/food-listings/" + firstListingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantityRemaining").value(6))
				.andExpect(jsonPath("$.status").value("PARTIALLY_ALLOCATED"));

		mockMvc.perform(post("/api/v1/food-requests/" + secondRequestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("quantity_unavailable"));

		mockMvc.perform(get("/api/v1/food-listings/" + secondListingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantityRemaining").value(10))
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		mockMvc.perform(get("/api/v1/food-listings/" + firstListingId + "/matches")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(0));
	}

	@Test
	void recipientCancellationReleasesAcceptedQuantityExactlyOnce() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User recipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Recipient");
		String providerToken = accessToken(provider);
		String recipientToken = accessToken(recipient);
		String listingId = createPublishedListing(providerToken, 10);
		String requirementId = saveRequirements(recipientToken, 8);
		String requestId = createRequest(recipientToken, listingId, requirementId, 4);
		mockMvc.perform(post("/api/v1/food-requests/" + requestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/food-requests/" + requestId + "/cancel")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.allocationStatus").value("CANCELLED"));
		mockMvc.perform(post("/api/v1/food-requests/" + requestId + "/cancel")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"));
		mockMvc.perform(get("/api/v1/food-listings/" + listingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantityRemaining").value(10))
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.food_allocation_events "
						+ "WHERE allocation_id = (SELECT id FROM feedconnect.food_allocations WHERE request_id = ?) "
						+ "AND action = 'CANCELLED'",
				Integer.class,
				UUID.fromString(requestId)));
	}

	@Test
	void rejectionAndExpiredAllocationHaveAuditableTerminalTransitions() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User rejectedRecipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Rejected");
		User acceptedRecipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Accepted");
		String providerToken = accessToken(provider);
		String rejectedToken = accessToken(rejectedRecipient);
		String acceptedToken = accessToken(acceptedRecipient);
		String rejectedListingId = createPublishedListing(providerToken, 10);
		String acceptedListingId = createPublishedListing(providerToken, 10);
		String rejectedRequirementId = saveRequirements(rejectedToken, 8);
		String acceptedRequirementId = saveRequirements(acceptedToken, 8);
		String rejectedRequestId = createRequest(rejectedToken, rejectedListingId, rejectedRequirementId, 3);
		String acceptedRequestId = createRequest(acceptedToken, acceptedListingId, acceptedRequirementId, 3);

		mockMvc.perform(post("/api/v1/food-requests/" + rejectedRequestId + "/reject")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/food-requests/" + rejectedRequestId + "/reject")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\":\"Unable to prepare pickup.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));
		mockMvc.perform(post("/api/v1/food-requests/" + rejectedRequestId + "/reject")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\":\"Unable to prepare pickup.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));

		mockMvc.perform(post("/api/v1/food-requests/" + acceptedRequestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk());
		jdbcTemplate.update(
				"UPDATE feedconnect.food_listings SET pickup_deadline = ? WHERE id = ?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)),
				UUID.fromString(acceptedListingId));
		assertEquals(1, foodListingService.expireDueListings());

		mockMvc.perform(get("/api/v1/food-listings/" + acceptedListingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("EXPIRED"))
				.andExpect(jsonPath("$.quantityRemaining").value(7));
		mockMvc.perform(get("/api/v1/providers/me/requests")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[?(@.id == '" + acceptedRequestId + "')].status")
						.value(org.hamcrest.Matchers.contains("EXPIRED")))
				.andExpect(jsonPath("$.content[?(@.id == '" + acceptedRequestId
						+ "')].allocationStatus").value(org.hamcrest.Matchers.contains("EXPIRED")));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.food_request_events "
						+ "WHERE request_id = ? AND action = 'EXPIRED'",
				Integer.class,
				UUID.fromString(acceptedRequestId)));
	}

	@Test
	void concurrentAcceptancesCannotOverAllocateAListing() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User firstRecipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "First");
		User secondRecipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Second");
		String providerToken = accessToken(provider);
		String firstToken = accessToken(firstRecipient);
		String secondToken = accessToken(secondRecipient);
		String listingId = createPublishedListing(providerToken, 5);
		String firstRequirement = saveRequirements(firstToken, 10);
		String secondRequirement = saveRequirements(secondToken, 10);
		String firstRequest = createRequest(firstToken, listingId, firstRequirement, 4);
		String secondRequest = createRequest(secondToken, listingId, secondRequirement, 4);

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Callable<Integer> firstAcceptance = () -> acceptConcurrently(providerToken, firstRequest, ready, start);
			Callable<Integer> secondAcceptance = () -> acceptConcurrently(providerToken, secondRequest, ready, start);
			Future<Integer> first = executor.submit(firstAcceptance);
			Future<Integer> second = executor.submit(secondAcceptance);
			assertTrue(ready.await(10, TimeUnit.SECONDS));
			start.countDown();
			List<Integer> outcomes = List.of(
					first.get(20, TimeUnit.SECONDS),
					second.get(20, TimeUnit.SECONDS));
			assertEquals(1, outcomes.stream().filter(value -> value == 200).count());
			assertEquals(1, outcomes.stream().filter(value -> value == 409).count());
		} finally {
			executor.shutdownNow();
		}

		mockMvc.perform(get("/api/v1/food-listings/" + listingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantityRemaining").value(1))
				.andExpect(jsonPath("$.status").value("PARTIALLY_ALLOCATED"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.food_allocations "
						+ "WHERE listing_id = ? AND status = 'RESERVED'",
				Integer.class,
				UUID.fromString(listingId)));
	}

	@Test
	void concurrentAcceptancesCannotOverAllocateRecipientCapacity() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User recipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Recipient");
		String providerToken = accessToken(provider);
		String recipientToken = accessToken(recipient);
		String firstListing = createPublishedListing(providerToken, 10);
		String secondListing = createPublishedListing(providerToken, 10);
		String requirement = saveRequirements(recipientToken, 5);
		String firstRequest = createRequest(recipientToken, firstListing, requirement, 4);
		String secondRequest = createRequest(recipientToken, secondListing, requirement, 4);

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Future<Integer> first = executor.submit(
					() -> acceptConcurrently(providerToken, firstRequest, ready, start));
			Future<Integer> second = executor.submit(
					() -> acceptConcurrently(providerToken, secondRequest, ready, start));
			assertTrue(ready.await(10, TimeUnit.SECONDS));
			start.countDown();
			List<Integer> outcomes = List.of(
					first.get(20, TimeUnit.SECONDS),
					second.get(20, TimeUnit.SECONDS));
			assertEquals(1, outcomes.stream().filter(value -> value == 200).count());
			assertEquals(1, outcomes.stream().filter(value -> value == 409).count());
		} finally {
			executor.shutdownNow();
		}

		assertEquals(4, jdbcTemplate.queryForObject(
				"SELECT sum(quantity_reserved) FROM feedconnect.food_allocations "
						+ "WHERE requirement_id = ? AND status = 'RESERVED'",
				java.math.BigDecimal.class,
				UUID.fromString(requirement)).intValueExact());
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.food_allocations "
						+ "WHERE requirement_id = ? AND status = 'RESERVED'",
				Integer.class,
				UUID.fromString(requirement)));
	}

	private int acceptConcurrently(
			String providerToken,
			String requestId,
			CountDownLatch ready,
			CountDownLatch start) throws Exception {
		ready.countDown();
		assertTrue(start.await(10, TimeUnit.SECONDS));
		MvcResult result = mockMvc.perform(post("/api/v1/food-requests/" + requestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andReturn();
		return result.getResponse().getStatus();
	}

	private String createPublishedListing(String providerToken, int quantity) throws Exception {
		Instant now = Instant.now();
		String body = "{\"title\":\"Food donation\",\"description\":\"Surplus\","
				+ "\"ingredients\":\"Rice\",\"quantity\":" + quantity + ",\"quantityUnit\":\"kg\","
				+ "\"preparedAt\":\"" + now.minusSeconds(60) + "\","
				+ "\"storageConditions\":\"Stored covered\","
				+ "\"pickupDeadline\":\"" + now.plusSeconds(3600) + "\","
				+ "\"ingredientsDisclosed\":true,\"storageDetailsDisclosed\":true,"
				+ "\"suitability\":[{\"animalCategory\":\"dogs\",\"foodRequirement\":\"standard\"}]}";
		String response = mockMvc.perform(post("/api/v1/food-listings")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String listingId = extractId(response);
		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/publish")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk());
		return listingId;
	}

	private String saveRequirements(String recipientToken, int capacity) throws Exception {
		String response = mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirements\":[{\"animalCategory\":\"dogs\","
								+ "\"foodRequirement\":\"standard\",\"capacity\":" + capacity
								+ ",\"capacityUnit\":\"kg\",\"available\":true}]}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return extractId(response);
	}

	private String createRequest(
			String recipientToken,
			String listingId,
			String requirementId,
			int quantity) throws Exception {
		String response = mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/requests")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirementId\":\"" + requirementId + "\",\"quantity\":" + quantity + "}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("REQUESTED"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		return extractId(response);
	}

	private User createVerifiedUser(UserRole role, User admin, String label) throws Exception {
		User user = createUser(role);
		String userToken = accessToken(user);
		String roleSpecificProfile = role == UserRole.FOOD_PROVIDER
				? ",\"provider\":{\"organizationName\":\"" + label + " Hostel\",\"providerType\":\"HOSTEL\"}"
				: ",\"recipient\":{\"organizationName\":\"" + label + " Animal Care\","
						+ "\"animalCategories\":\"Dogs\",\"foodRequirements\":\"Standard\","
						+ "\"capacity\":10,\"capacityUnit\":\"kg\",\"availability\":\"Daily\"}";
		String profile = "{\"contactName\":\"" + label + " Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\",\"latitude\":12.5,\"longitude\":77.2"
				+ roleSpecificProfile + "}";
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(userToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(profile))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/v1/admin/users/" + user.getId() + "/verification")
						.header("Authorization", bearer(accessToken(admin)))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"VERIFIED\"}"))
				.andExpect(status().isOk());
		return user;
	}

	private User createUser(UserRole role) {
		String email = "phase6-" + UUID.randomUUID() + "@example.org";
		return userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode("FoodAllocationTestPassword!2026"),
				role));
	}

	private String extractId(String response) {
		java.util.regex.Matcher matcher = java.util.regex.Pattern
				.compile("\"id\":\"([0-9a-fA-F-]+)\"")
				.matcher(response);
		if (!matcher.find()) {
			throw new AssertionError("Response did not contain an id.");
		}
		return matcher.group(1);
	}

	private String accessToken(User user) {
		return jwtTokenService.issueTokens(user).accessToken();
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private void cleanupTestData() {
		String providerListingIds = "SELECT id FROM feedconnect.food_listings WHERE provider_id IN ("
				+ TEST_USER_IDS + ")";
		String relatedRequestIds = "SELECT id FROM feedconnect.food_requests WHERE recipient_id IN ("
				+ TEST_USER_IDS + ") OR listing_id IN (" + providerListingIds + ")";
		jdbcTemplate.update(
				"DELETE FROM feedconnect.food_allocation_events WHERE allocation_id IN "
						+ "(SELECT id FROM feedconnect.food_allocations WHERE request_id IN ("
						+ relatedRequestIds + "))");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.food_allocations WHERE request_id IN (" + relatedRequestIds + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.food_requests WHERE recipient_id IN (" + TEST_USER_IDS + ") "
						+ "OR listing_id IN (" + providerListingIds + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.food_listings WHERE provider_id IN (" + TEST_USER_IDS + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.recipient_requirement_events WHERE actor_user_id IN ("
						+ TEST_USER_IDS + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.recipient_requirements WHERE recipient_user_id IN ("
						+ TEST_USER_IDS + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.user_profiles WHERE user_id IN (" + TEST_USER_IDS + ") "
						+ "OR verified_by IN (" + TEST_USER_IDS + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.profile_verification_events WHERE user_id IN ("
						+ TEST_USER_IDS + ") OR actor_user_id IN (" + TEST_USER_IDS + ")");
		jdbcTemplate.update(
				"DELETE FROM feedconnect.users WHERE email LIKE 'phase6-%@example.org'");
	}
}
