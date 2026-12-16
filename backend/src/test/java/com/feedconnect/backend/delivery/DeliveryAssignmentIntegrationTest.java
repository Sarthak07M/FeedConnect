package com.feedconnect.backend.delivery;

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
import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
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
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
class DeliveryAssignmentIntegrationTest {

	private static final String TEST_USER_IDS =
			"SELECT id FROM feedconnect.users WHERE email LIKE 'phase7-%@example.org'";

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
	void partnerAvailabilityAndHandoffTransitionsAreOwnedAndAudited() throws Exception {
		TestActors actors = actors();
		String assignmentId = createAcceptedAssignment(actors);
		String partnerToken = accessToken(actors.partner());
		String otherPartnerToken = accessToken(actors.otherPartner());

		mockMvc.perform(get("/api/v1/delivery-partners/me/assignments/available")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("partner_unavailable"));

		setAvailability(partnerToken, true);
		mockMvc.perform(get("/api/v1/delivery-partners/me/assignments/available")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].pickupAddress").doesNotExist())
				.andExpect(jsonPath("$.content[0].destinationAddress").doesNotExist())
				.andExpect(jsonPath("$.content[0].pickupLatitude").doesNotExist())
				.andExpect(jsonPath("$.content[0].destinationLatitude").doesNotExist());

		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(accessToken(actors.recipient()))))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ASSIGNED"))
				.andExpect(jsonPath("$.pickupAddress").value("Main Street 1, Test City, Test Region, 12345, US"))
				.andExpect(jsonPath("$.destinationAddress").value("Main Street 1, Test City, Test Region, 12345, US"))
				.andExpect(jsonPath("$.pickupLatitude").value(12.5))
				.andExpect(jsonPath("$.destinationLatitude").value(12.5));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ASSIGNED"));
		mockMvc.perform(get("/api/v1/delivery-partners/me/availability")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(false));

		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
						.header("Authorization", bearer(otherPartnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"123456\"}"))
				.andExpect(status().isNotFound());
		String pickupCode = issueOtp(assignmentId, "pickup-otp", accessToken(actors.provider()));
		assertNotEquals(pickupCode, jdbcTemplate.queryForObject(
				"SELECT code_digest FROM feedconnect.otp_challenges "
						+ "WHERE assignment_id = ? AND purpose = 'PICKUP'",
				String.class,
				UUID.fromString(assignmentId)));
		String invalidPickupCode = pickupCode.equals("000000") ? "000001" : "000000";
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + invalidPickupCode + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("invalid_otp"));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + pickupCode + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PICKED_UP"));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + pickupCode + "\"}"))
				.andExpect(status().isConflict());
		assertEquals("CONSUMED", jdbcTemplate.queryForObject(
				"SELECT status FROM feedconnect.otp_challenges "
						+ "WHERE assignment_id = ? AND purpose = 'PICKUP'",
				String.class,
				UUID.fromString(assignmentId)));
		String deliveryCode = issueOtp(assignmentId, "delivery-otp", accessToken(actors.recipient()));
		String invalidDeliveryCode = deliveryCode.equals("000000") ? "000001" : "000000";
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/delivery")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + invalidDeliveryCode
								+ "\",\"quantityDelivered\":3.5}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("invalid_otp"));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/delivery")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"code\":\"" + deliveryCode
								+ "\",\"quantityDelivered\":3.5,\"notes\":\"Delivered in sealed containers.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DELIVERED"))
				.andExpect(jsonPath("$.quantityDelivered").value(3.5));
		mockMvc.perform(get("/api/v1/delivery-partners/me/availability")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(true));

		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/utilization")
						.header("Authorization", bearer(accessToken(actors.recipient())))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"UTILIZED\",\"quantityUtilized\":3.5}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.quantityReceived").value(3.5))
				.andExpect(jsonPath("$.quantityUtilized").value(3.5));
		assertEquals(4, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.delivery_assignment_events "
						+ "WHERE assignment_id = ?",
				Integer.class,
				UUID.fromString(assignmentId)));
		assertEquals(10, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.audit_events "
						+ "WHERE aggregate_type = 'DELIVERY_ASSIGNMENT' AND aggregate_id = ?",
				Integer.class,
				UUID.fromString(assignmentId)));
		assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
				"UPDATE feedconnect.audit_events SET action = 'ALTERED' "
						+ "WHERE aggregate_type = 'DELIVERY_ASSIGNMENT' AND aggregate_id = ?",
				UUID.fromString(assignmentId)));
	}

	@Test
	void expiredAndRepeatedlyInvalidCodesNeverAdvancePickup() throws Exception {
		TestActors actors = actors();
		String assignmentId = createAcceptedAssignment(actors);
		String partnerToken = accessToken(actors.partner());
		setAvailability(partnerToken, true);
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
				.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk());

		String expiredCode = issueOtp(assignmentId, "pickup-otp", accessToken(actors.provider()));
		jdbcTemplate.update(
				"UPDATE feedconnect.otp_challenges SET created_at = now() - interval '20 minutes', "
				+ "expires_at = now() - interval '10 minutes' "
				+ "WHERE assignment_id = ? AND purpose = 'PICKUP'",
				UUID.fromString(assignmentId));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
				.header("Authorization", bearer(partnerToken))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"" + expiredCode + "\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("otp_expired"));
		assertEquals("EXPIRED", jdbcTemplate.queryForObject(
				"SELECT status FROM feedconnect.otp_challenges WHERE assignment_id = ?",
				String.class,
				UUID.fromString(assignmentId)));

		String activeCode = issueOtp(assignmentId, "pickup-otp", accessToken(actors.provider()));
		String wrongCode = activeCode.equals("000000") ? "000001" : "000000";
		for (int attempt = 1; attempt <= 5; attempt++) {
			var result = mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup")
					.header("Authorization", bearer(partnerToken))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"code\":\"" + wrongCode + "\"}"))
					.andReturn();
			assertEquals(attempt == 5 ? 409 : 400, result.getResponse().getStatus());
		}
		assertEquals("LOCKED", jdbcTemplate.queryForObject(
				"SELECT status FROM feedconnect.otp_challenges "
				+ "WHERE assignment_id = ? AND purpose = 'PICKUP' AND status = 'LOCKED'",
				String.class,
				UUID.fromString(assignmentId)));
		assertEquals(5, jdbcTemplate.queryForObject(
				"SELECT attempt_count FROM feedconnect.otp_challenges "
				+ "WHERE assignment_id = ? AND purpose = 'PICKUP' AND status = 'LOCKED'",
				Integer.class,
				UUID.fromString(assignmentId)));
		assertEquals("ASSIGNED", jdbcTemplate.queryForObject(
				"SELECT status FROM feedconnect.delivery_assignments WHERE id = ?",
				String.class,
				UUID.fromString(assignmentId)));
	}

	@Test
	void pickupCodeIssuanceIsRateLimitedPerAssignmentAndPurpose() throws Exception {
		TestActors actors = actors();
		String assignmentId = createAcceptedAssignment(actors);
		String partnerToken = accessToken(actors.partner());
		setAvailability(partnerToken, true);
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk());
		String providerToken = accessToken(actors.provider());
		for (int issuance = 0; issuance < 5; issuance++) {
			issueOtp(assignmentId, "pickup-otp", providerToken);
		}
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/pickup-otp")
				.header("Authorization", bearer(providerToken)))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("otp_issue_limit"));
	}

	@Test
	void notificationsPersistForWorkflowActorsAndCanOnlyBeReadByTheirOwner() throws Exception {
		TestActors actors = actors();
		String partnerToken = accessToken(actors.partner());
		setAvailability(partnerToken, true);
		createAcceptedAssignment(actors);

		String providerNotification = mockMvc.perform(get("/api/v1/notifications?unreadOnly=true")
						.header("Authorization", bearer(accessToken(actors.provider()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].type").value("FOOD_REQUEST_CREATED"))
				.andExpect(jsonPath("$.content[0].readAt").doesNotExist())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String notificationId = extractField(providerNotification, "id");
		mockMvc.perform(get("/api/v1/notifications/unread-count")
						.header("Authorization", bearer(accessToken(actors.recipient()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(2));
		mockMvc.perform(get("/api/v1/notifications")
						.header("Authorization", bearer(partnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].type").value("DELIVERY_ASSIGNMENT_AVAILABLE"));
		mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
						.header("Authorization", bearer(accessToken(actors.recipient()))))
				.andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
						.header("Authorization", bearer(accessToken(actors.provider()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.readAt").exists());
		mockMvc.perform(get("/api/v1/notifications/unread-count")
						.header("Authorization", bearer(accessToken(actors.provider()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(1));
	}

	@Test
	void rejectionAndAdminReassignmentReturnAssignmentToOpenQueue() throws Exception {
		TestActors actors = actors();
		String assignmentId = createAcceptedAssignment(actors);
		String firstPartnerToken = accessToken(actors.partner());
		String secondPartnerToken = accessToken(actors.otherPartner());
		String adminToken = accessToken(actors.admin());
		setAvailability(firstPartnerToken, true);
		setAvailability(secondPartnerToken, true);

		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(firstPartnerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/reject")
						.header("Authorization", bearer(firstPartnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\":\"Unable to complete pickup.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"));
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(secondPartnerToken)))
				.andExpect(status().isConflict());
		mockMvc.perform(post("/api/v1/admin/delivery-assignments/" + assignmentId + "/reassign")
						.header("Authorization", bearer(adminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\":\"Reassigned after partner rejection.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("OPEN"))
				.andExpect(jsonPath("$.partnerId").doesNotExist());
		mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(secondPartnerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.partnerId").value(actors.otherPartner().getId().toString()));

		assertEquals(5, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.delivery_assignment_events "
						+ "WHERE assignment_id = ?",
				Integer.class,
				UUID.fromString(assignmentId)));
	}

	@Test
	void concurrentPartnersCannotAcceptSameAssignmentAndCancellationReleasesPartner() throws Exception {
		TestActors actors = actors();
		String assignmentId = createAcceptedAssignment(actors);
		String firstToken = accessToken(actors.partner());
		String secondToken = accessToken(actors.otherPartner());
		setAvailability(firstToken, true);
		setAvailability(secondToken, true);

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			Callable<Integer> firstAcceptance = () ->
					acceptConcurrently(firstToken, assignmentId, ready, start);
			Callable<Integer> secondAcceptance = () ->
					acceptConcurrently(secondToken, assignmentId, ready, start);
			Future<Integer> first = executor.submit(firstAcceptance);
			Future<Integer> second = executor.submit(secondAcceptance);
			assertTrue(ready.await(10, TimeUnit.SECONDS));
			start.countDown();
			List<Integer> outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
			assertEquals(1, outcomes.stream().filter(value -> value == 200).count());
			assertEquals(1, outcomes.stream().filter(value -> value == 409).count());
		} finally {
			executor.shutdownNow();
		}

		UUID assignedPartner = UUID.fromString(jdbcTemplate.queryForObject(
				"SELECT partner_id FROM feedconnect.delivery_assignments WHERE id = ?",
				String.class,
				UUID.fromString(assignmentId)));
		String assignedToken = assignedPartner.equals(actors.partner().getId())
				? firstToken
				: secondToken;
		mockMvc.perform(post("/api/v1/food-requests/" + acceptedRequestId(assignmentId) + "/cancel")
						.header("Authorization", bearer(accessToken(actors.recipient()))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.deliveryAssignmentStatus").value("CANCELLED"));
		mockMvc.perform(get("/api/v1/delivery-partners/me/availability")
						.header("Authorization", bearer(assignedToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(true));
		assertEquals(DeliveryAssignmentStatus.CANCELLED, jdbcTemplate.queryForObject(
				"SELECT status FROM feedconnect.delivery_assignments WHERE id = ?",
				(result, row) -> DeliveryAssignmentStatus.valueOf(result.getString(1)),
				UUID.fromString(assignmentId)));
	}

	private int acceptConcurrently(
			String partnerToken,
			String assignmentId,
			CountDownLatch ready,
			CountDownLatch start) throws Exception {
		ready.countDown();
		assertTrue(start.await(10, TimeUnit.SECONDS));
		MvcResult result = mockMvc.perform(post("/api/v1/delivery-assignments/" + assignmentId + "/accept")
						.header("Authorization", bearer(partnerToken)))
				.andReturn();
		return result.getResponse().getStatus();
	}

	private TestActors actors() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createVerifiedUser(UserRole.FOOD_PROVIDER, admin, "Provider");
		User recipient = createVerifiedUser(UserRole.ANIMAL_NGO, admin, "Recipient");
		User partner = createVerifiedUser(UserRole.DELIVERY_PARTNER, admin, "Partner");
		User otherPartner = createVerifiedUser(UserRole.DELIVERY_PARTNER, admin, "OtherPartner");
		return new TestActors(admin, provider, recipient, partner, otherPartner);
	}

	private String createAcceptedAssignment(TestActors actors) throws Exception {
		String providerToken = accessToken(actors.provider());
		String recipientToken = accessToken(actors.recipient());
		String listingId = createPublishedListing(providerToken);
		String requirementId = saveRequirements(recipientToken);
		String requestId = createRequest(recipientToken, listingId, requirementId);
		String response = mockMvc.perform(post("/api/v1/food-requests/" + requestId + "/accept")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allocationStatus").value("RESERVED"))
				.andExpect(jsonPath("$.deliveryAssignmentStatus").value("OPEN"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		return extractField(response, "deliveryAssignmentId");
	}

	private String acceptedRequestId(String assignmentId) {
		return jdbcTemplate.queryForObject(
				"""
				SELECT request.id
				FROM feedconnect.food_requests request
				JOIN feedconnect.food_allocations allocation ON allocation.request_id = request.id
				JOIN feedconnect.delivery_assignments assignment ON assignment.allocation_id = allocation.id
				WHERE assignment.id = ?
				""",
				String.class,
				UUID.fromString(assignmentId));
	}

	private void setAvailability(String partnerToken, boolean available) throws Exception {
		mockMvc.perform(put("/api/v1/delivery-partners/me/availability")
						.header("Authorization", bearer(partnerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"available\":" + available + "}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(available));
	}

	private String createPublishedListing(String providerToken) throws Exception {
		Instant now = Instant.now();
		String body = "{\"title\":\"Food donation\",\"description\":\"Surplus\","
				+ "\"ingredients\":\"Rice\",\"quantity\":10,\"quantityUnit\":\"kg\","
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
		String listingId = extractField(response, "id");
		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/publish")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk());
		return listingId;
	}

	private String issueOtp(String assignmentId, String purpose, String issuerToken) throws Exception {
		MvcResult result = mockMvc.perform(post(
						"/api/v1/delivery-assignments/" + assignmentId + "/" + purpose)
						.header("Authorization", bearer(issuerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.expiresAt").exists())
				.andReturn();
		assertEquals("no-store", result.getResponse().getHeader("Cache-Control"));
		return extractField(result.getResponse().getContentAsString(), "code");
	}

	private String saveRequirements(String recipientToken) throws Exception {
		String response = mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirements\":[{\"animalCategory\":\"dogs\","
								+ "\"foodRequirement\":\"standard\",\"capacity\":8,"
								+ "\"capacityUnit\":\"kg\",\"available\":true}]}"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return extractField(response, "id");
	}

	private String createRequest(String recipientToken, String listingId, String requirementId) throws Exception {
		String response = mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/requests")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirementId\":\"" + requirementId + "\",\"quantity\":4}"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return extractField(response, "id");
	}

	private User createVerifiedUser(UserRole role, User admin, String label) throws Exception {
		User user = createUser(role);
		String userToken = accessToken(user);
		String roleSpecificProfile = switch (role) {
			case FOOD_PROVIDER -> ",\"provider\":{\"organizationName\":\"" + label
					+ " Hostel\",\"providerType\":\"HOSTEL\"}";
			case ANIMAL_NGO -> ",\"recipient\":{\"organizationName\":\"" + label
					+ " Animal Care\",\"animalCategories\":\"Dogs\",\"foodRequirements\":\"Standard\","
					+ "\"capacity\":10,\"capacityUnit\":\"kg\",\"availability\":\"Daily\"}";
			case DELIVERY_PARTNER -> ",\"deliveryPartner\":{\"partnerType\":\"VOLUNTEER\","
					+ "\"transportMode\":\"bicycle\",\"availability\":\"Daily\"}";
			default -> throw new IllegalArgumentException("Role does not require a role-specific profile.");
		};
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
		String email = "phase7-" + UUID.randomUUID() + "@example.org";
		return userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode("DeliveryAssignmentTestPassword!2026"),
				role));
	}

	private String extractField(String response, String name) {
		java.util.regex.Matcher matcher = java.util.regex.Pattern
				.compile("\"" + name + "\":\"([0-9a-fA-F-]+)\"")
				.matcher(response);
		if (!matcher.find()) {
			throw new AssertionError("Response did not contain " + name + ".");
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
				"DELETE FROM feedconnect.users WHERE email LIKE 'phase7-%@example.org'");
	}

	private record TestActors(
			User admin,
			User provider,
			User recipient,
			User partner,
			User otherPartner) {
	}
}
