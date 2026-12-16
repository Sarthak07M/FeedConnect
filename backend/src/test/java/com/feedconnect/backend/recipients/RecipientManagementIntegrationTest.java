package com.feedconnect.backend.recipients;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.auth.service.JwtTokenService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class RecipientManagementIntegrationTest {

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

	private final List<String> testEmails = new ArrayList<>();

	@BeforeEach
	void removeStaleTestAccounts() {
		cleanupMatchingTestAccounts();
	}

	@AfterEach
	void removeTestAccounts() {
		for (String email : testEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_requests WHERE listing_id IN "
							+ "(SELECT id FROM feedconnect.food_listings WHERE provider_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?))",
					email);
		}
		for (String email : testEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_listings WHERE provider_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
		}
		for (String email : testEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.recipient_requirement_events WHERE actor_user_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
		}
		for (int index = testEmails.size() - 1; index >= 0; index--) {
			jdbcTemplate.update("DELETE FROM feedconnect.users WHERE email = ?", testEmails.get(index));
		}
	}

	private void cleanupMatchingTestAccounts() {
		List<String> staleEmails = jdbcTemplate.queryForList(
				"SELECT email FROM feedconnect.users WHERE email LIKE 'phase5-%@example.org' ORDER BY created_at DESC",
				String.class);
		for (String email : staleEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_requests WHERE recipient_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_requests WHERE listing_id IN "
							+ "(SELECT id FROM feedconnect.food_listings WHERE provider_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?))",
					email);
		}
		for (String email : staleEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_listings WHERE provider_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
			jdbcTemplate.update(
					"DELETE FROM feedconnect.recipient_requirement_events WHERE actor_user_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
		}
		for (String email : staleEmails) {
			jdbcTemplate.update("DELETE FROM feedconnect.users WHERE email = ?", email);
		}
	}

	@Test
	void verifiedRecipientManagesCapacityDiscoversByDistanceAndCreatesRequest() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User provider = createUser(UserRole.FOOD_PROVIDER);
		String adminToken = accessToken(admin);
		String providerToken = accessToken(provider);
		saveAndVerifyProfile(provider, providerToken, admin, adminToken, providerProfile());
		String listingId = createPublishedListing(providerToken);

		User recipient = createUser(UserRole.ANIMAL_NGO);
		String recipientToken = accessToken(recipient);
		saveAndVerifyProfile(recipient, recipientToken, admin, adminToken, recipientProfile());

		String requirements = mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(requirementsJson(5, true)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].animalCategory").value("dogs"))
				.andExpect(jsonPath("$[0].foodRequirement").value("standard"))
				.andExpect(jsonPath("$[0].capacityUnit").value("kg"))
				.andExpect(jsonPath("$[0].available").value(true))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String requirementId = extractId(requirements);

		mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(requirementsJson(4, false)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(requirementId))
				.andExpect(jsonPath("$[0].capacity").value(4))
				.andExpect(jsonPath("$[0].available").value(false));
		mockMvc.perform(get("/api/v1/food-listings/discover")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(0));
		mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(requirementsJson(4, true)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(requirementId));

		String discovery = mockMvc.perform(get("/api/v1/food-listings/discover")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(listingId))
				.andExpect(jsonPath("$.content[0].distanceKm").value(
						org.hamcrest.Matchers.greaterThan(0.0)))
				.andExpect(jsonPath("$.content[0].pickupLatitude").value(12.54))
				.andExpect(jsonPath("$.content[0].pickupLongitude").value(77.21))
				.andExpect(jsonPath("$.content[0].pickupAddress").doesNotExist())
				.andReturn()
				.getResponse()
				.getContentAsString();
		org.junit.jupiter.api.Assertions.assertTrue(discovery.contains("PROVISIONAL_ELIGIBLE"));

		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/requests")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirementId\":\"" + requirementId + "\",\"quantity\":3}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("REQUESTED"))
				.andExpect(jsonPath("$.quantityUnit").value("kg"));

		mockMvc.perform(get("/api/v1/recipients/me/requests")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].listingId").value(listingId));
		mockMvc.perform(get("/api/v1/providers/me/requests")
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].recipientId").value(recipient.getId().toString()));

		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/requests")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirementId\":\"" + requirementId + "\",\"quantity\":1}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("duplicate_food_request"));
		mockMvc.perform(get("/api/v1/food-listings/discover")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(0));

		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.flyway_schema_history WHERE version = '6' AND success",
				Integer.class));
	}

	@Test
	void recipientOwnershipVerificationAndCapacityValidationAreEnforced() throws Exception {
		User admin = createUser(UserRole.ADMIN);
		User recipient = createUser(UserRole.INDIVIDUAL_FEEDER);
		String recipientToken = accessToken(recipient);
		mockMvc.perform(get("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("recipient_not_verified"));

		saveAndVerifyProfile(recipient, recipientToken, admin, accessToken(admin),
				recipientProfile().replace("\"organizationName\":\"Animal Care NGO\",", ""));
		mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(recipientToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirements\":[{\"animalCategory\":\"dogs\","
								+ "\"foodRequirement\":\"standard\",\"capacity\":0,"
								+ "\"capacityUnit\":\"kg\",\"available\":true}]}"))
				.andExpect(status().isBadRequest());

		User provider = createUser(UserRole.FOOD_PROVIDER);
		mockMvc.perform(put("/api/v1/recipients/me/requirements")
						.header("Authorization", bearer(accessToken(provider)))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"requirements\":[]}"))
				.andExpect(status().isForbidden());
	}

	private String createPublishedListing(String providerToken) throws Exception {
		Instant now = Instant.now();
		String listingJson = "{\"title\":\"Food donation\",\"description\":\"Surplus\","
				+ "\"ingredients\":\"Rice\",\"quantity\":10,\"quantityUnit\":\"kg\","
				+ "\"preparedAt\":\"" + now.minusSeconds(60) + "\","
				+ "\"storageConditions\":\"Stored covered\","
				+ "\"pickupDeadline\":\"" + now.plusSeconds(3600) + "\","
				+ "\"ingredientsDisclosed\":true,\"storageDetailsDisclosed\":true,"
				+ "\"suitability\":[{\"animalCategory\":\"dogs\",\"foodRequirement\":\"standard\"}]}";
		String response = mockMvc.perform(post("/api/v1/food-listings")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(listingJson))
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

	private void saveAndVerifyProfile(
			User user,
			String userToken,
			User admin,
			String adminToken,
			String profile) throws Exception {
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(userToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(profile))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/v1/admin/users/" + user.getId() + "/verification")
						.header("Authorization", bearer(adminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"VERIFIED\"}"))
				.andExpect(status().isOk());
	}

	private String providerProfile() {
		return "{\"contactName\":\"Provider Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\",\"latitude\":12.54321,\"longitude\":77.21234,"
				+ "\"provider\":{\"organizationName\":\"North Hostel\",\"providerType\":\"HOSTEL\"}}";
	}

	private String requirementsJson(int capacity, boolean available) {
		return "{\"requirements\":[{\"animalCategory\":\" Dogs \","
				+ "\"foodRequirement\":\" Standard \",\"capacity\":" + capacity
				+ ",\"capacityUnit\":\"KG\",\"available\":" + available
				+ ",\"availabilityNotes\":\"Available today\"}]}";
	}

	private String recipientProfile() {
		return "{\"contactName\":\"Recipient Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Feeding Site 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\",\"latitude\":12.5,\"longitude\":77.2,"
				+ "\"recipient\":{\"organizationName\":\"Animal Care NGO\",\"animalCategories\":\"Dogs\","
				+ "\"foodRequirements\":\"Standard\",\"capacity\":10,\"capacityUnit\":\"kg\","
				+ "\"availability\":\"Daily\"}}";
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

	private User createUser(UserRole role) {
		String email = "phase5-" + UUID.randomUUID() + "@example.org";
		testEmails.add(email);
		return userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode("RecipientTestPassword!2026"),
				role));
	}

	private String accessToken(User user) {
		return jwtTokenService.issueTokens(user).accessToken();
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}
}
