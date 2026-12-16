package com.feedconnect.backend.food;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.auth.service.JwtTokenService;
import com.feedconnect.backend.food.service.FoodListingService;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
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
class FoodListingIntegrationTest {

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

	private final List<String> testEmails = new ArrayList<>();

	@AfterEach
	void removeTestAccounts() {
		for (String email : testEmails) {
			jdbcTemplate.update(
					"DELETE FROM feedconnect.food_listings WHERE provider_id = "
							+ "(SELECT id FROM feedconnect.users WHERE email = ?)",
					email);
		}
		for (String email : testEmails) {
			jdbcTemplate.update("DELETE FROM feedconnect.users WHERE email = ?", email);
		}
	}

	@Test
	void verifiedProviderCanCreatePublishWithdrawAndPageOwnedListings() throws Exception {
		User provider = createVerifiedProvider();
		String token = accessToken(provider);
		String listingId = createDraft(provider, token, listingJson(true, true));

		mockMvc.perform(get("/api/v1/food-listings/mine")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].status").value("DRAFT"))
				.andExpect(jsonPath("$.content[0].eligibilityStatus").value("PROVISIONAL_ELIGIBLE"));

		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/publish")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		mockMvc.perform(put("/api/v1/food-listings/" + listingId)
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(listingJson(true, true)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("listing_not_editable"));

		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/withdraw")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("WITHDRAWN"));

		mockMvc.perform(get("/api/v1/food-listings/mine?page=0&size=1")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.last").value(true));
	}

	@Test
	void providerVerificationOwnershipAndDeclarationsAreEnforced() throws Exception {
		User provider = createUser(UserRole.FOOD_PROVIDER);
		User anotherProvider = createVerifiedProvider();
		String providerToken = accessToken(provider);
		String anotherToken = accessToken(anotherProvider);

		mockMvc.perform(post("/api/v1/food-listings")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(listingJson(true, true)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("provider_not_verified"));

		String listingId = createDraft(anotherProvider, anotherToken, listingJson(false, true));
		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/publish")
						.header("Authorization", bearer(anotherToken)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("listing_not_eligible"));

		mockMvc.perform(get("/api/v1/food-listings/" + listingId)
						.header("Authorization", bearer(providerToken)))
				.andExpect(status().isNotFound());

		mockMvc.perform(post("/api/v1/food-listings")
						.header("Authorization", bearer(anotherToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(listingJson(true, true).replace("\"quantity\":10.000", "\"quantity\":0")))
				.andExpect(status().isBadRequest());
	}

	@Test
	void expirationJobMarksDueActiveListingsAndRecordsMigration() throws Exception {
		User provider = createVerifiedProvider();
		String token = accessToken(provider);
		String listingId = createDraft(provider, token, listingJson(true, true));
		mockMvc.perform(post("/api/v1/food-listings/" + listingId + "/publish")
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk());

		jdbcTemplate.update(
				"UPDATE feedconnect.food_listings SET pickup_deadline = ? WHERE id = ?",
				java.sql.Timestamp.from(Instant.now().minusSeconds(1)),
				UUID.fromString(listingId));

		assertEquals(1, foodListingService.expireDueListings());
		mockMvc.perform(get("/api/v1/food-listings/" + listingId)
						.header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("EXPIRED"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.food_listing_events "
						+ "WHERE listing_id = ? AND action = 'EXPIRED'",
				Integer.class,
				UUID.fromString(listingId)));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.flyway_schema_history WHERE version = '5' AND success",
				Integer.class));
	}

	private String createDraft(User provider, String token, String json) throws Exception {
		String response = mockMvc.perform(post("/api/v1/food-listings")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("DRAFT"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		java.util.regex.Matcher matcher = java.util.regex.Pattern
				.compile("\"id\":\"([0-9a-fA-F-]+)\"")
				.matcher(response);
		if (!matcher.find()) {
			throw new AssertionError("Food listing response did not contain an id.");
		}
		return matcher.group(1);
	}

	private User createVerifiedProvider() throws Exception {
		User provider = createUser(UserRole.FOOD_PROVIDER);
		User admin = createUser(UserRole.ADMIN);
		String providerToken = accessToken(provider);
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"contactName\":\"Provider Contact\",\"phoneNumber\":\"+1 555 123 4567\","
								+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\","
								+ "\"region\":\"Test Region\",\"postalCode\":\"12345\",\"countryCode\":\"US\","
								+ "\"latitude\":12.5,\"longitude\":77.2,"
								+ "\"provider\":{\"organizationName\":\"North Hostel\",\"providerType\":\"HOSTEL\"}}"))
				.andExpect(status().isOk());
		mockMvc.perform(patch("/api/v1/admin/users/" + provider.getId() + "/verification")
						.header("Authorization", bearer(accessToken(admin)))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"VERIFIED\"}"))
				.andExpect(status().isOk());
		return provider;
	}

	private String listingJson(boolean ingredientsDisclosed, boolean storageDisclosed) throws Exception {
		Instant now = Instant.now();
		return "{\"title\":\"Prepared food surplus\",\"description\":\"Freshly prepared\","
				+ "\"ingredients\":\"Rice, vegetables\",\"quantity\":10.000,\"quantityUnit\":\"kg\","
				+ "\"preparedAt\":\"" + now.minusSeconds(60) + "\","
				+ "\"storageConditions\":\"Stored in covered containers\","
				+ "\"pickupDeadline\":\"" + now.plusSeconds(3600) + "\","
				+ "\"ingredientsDisclosed\":" + ingredientsDisclosed
				+ ",\"storageDetailsDisclosed\":" + storageDisclosed
				+ ",\"suitability\":[{\"animalCategory\":\"Dogs\",\"foodRequirement\":\"standard\"}]}";
	}

	private User createUser(UserRole role) {
		String email = "phase4-" + UUID.randomUUID() + "@example.org";
		testEmails.add(email);
		return userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode("FoodListingTestPassword!2026"),
				role));
	}

	private String accessToken(User user) {
		return jwtTokenService.issueTokens(user).accessToken();
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}
}
