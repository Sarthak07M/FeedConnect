package com.feedconnect.backend.users;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.auth.service.JwtTokenService;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@TestPropertySource(properties = {
		"feedconnect.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
class UserProfileIntegrationTest {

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

	@AfterEach
	void removeTestAccounts() {
		for (String email : testEmails) {
			jdbcTemplate.update("DELETE FROM feedconnect.users WHERE email = ?", email);
		}
	}

	@Test
	void createsAndUpdatesOwnedProviderProfile() throws Exception {
		User provider = createUser(UserRole.FOOD_PROVIDER);
		User anotherProvider = createUser(UserRole.FOOD_PROVIDER);
		String token = accessToken(provider);

		mockMvc.perform(get("/api/v1/users/me/profile"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/users/me/profile").header("Authorization", bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profileComplete").value(false))
				.andExpect(jsonPath("$.verificationStatus").value("NOT_SUBMITTED"));

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"contactName\":\"Provider Contact\","
								+ "\"provider\":{\"organizationName\":\"North Hostel\"}}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.profileComplete").value(false))
				.andExpect(jsonPath("$.verificationStatus").value("PENDING"));

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(providerProfile("North Hostel", "HOSTEL")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("FOOD_PROVIDER"))
				.andExpect(jsonPath("$.provider.organizationName").value("North Hostel"))
				.andExpect(jsonPath("$.profileComplete").value(true))
				.andExpect(jsonPath("$.verificationStatus").value("PENDING"));

		mockMvc.perform(get("/api/v1/users/me/profile")
						.header("Authorization", bearer(accessToken(anotherProvider))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.provider").doesNotExist())
				.andExpect(jsonPath("$.profileComplete").value(false));
	}

	@Test
	void rejectsMismatchedRoleDetailsAndInvalidCoordinates() throws Exception {
		User provider = createUser(UserRole.FOOD_PROVIDER);
		String token = accessToken(provider);

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"recipient\":{\"animalCategories\":\"dogs\"}}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("profile_role_mismatch"));

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"latitude\":12.5}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("invalid_coordinates"));

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"provider\":{\"providerType\":\"UNKNOWN\"}}"))
				.andExpect(status().isBadRequest());

		User feeder = createUser(UserRole.INDIVIDUAL_FEEDER);
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(accessToken(feeder)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(feederProfile("Feeder Group")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("profile_role_mismatch"));
	}

	@Test
	void supportsRecipientAndDeliveryRoleProfiles() throws Exception {
		User ngo = createUser(UserRole.ANIMAL_NGO);
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(accessToken(ngo)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(ngoProfile()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recipient.organizationName").value("Animal Care NGO"))
				.andExpect(jsonPath("$.profileComplete").value(true));

		User feeder = createUser(UserRole.INDIVIDUAL_FEEDER);
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(accessToken(feeder)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(feederProfile(null)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.recipient.organizationName").doesNotExist())
				.andExpect(jsonPath("$.profileComplete").value(true));

		User partner = createUser(UserRole.DELIVERY_PARTNER);
		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(accessToken(partner)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(deliveryProfile()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.deliveryPartner.partnerType").value("VOLUNTEER"))
				.andExpect(jsonPath("$.profileComplete").value(true));
	}

	@Test
	void adminReviewsProfilesAndProfileChangesResetVerification() throws Exception {
		User ngo = createUser(UserRole.ANIMAL_NGO);
		User admin = createUser(UserRole.ADMIN);
		String userToken = accessToken(ngo);
		String adminToken = accessToken(admin);

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(userToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(ngoProfile()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.verificationStatus").value("PENDING"));

		mockMvc.perform(get("/api/v1/admin/profiles/pending").header("Authorization", bearer(adminToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].userId").value(hasItem(ngo.getId().toString())));
		mockMvc.perform(get("/api/v1/admin/profiles/pending?size=51")
						.header("Authorization", bearer(adminToken)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("invalid_page"));

		mockMvc.perform(patch("/api/v1/admin/users/" + ngo.getId() + "/verification")
						.header("Authorization", bearer(userToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"VERIFIED\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/v1/admin/users/" + ngo.getId() + "/profile")
						.header("Authorization", bearer(userToken)))
				.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/v1/admin/users/" + ngo.getId() + "/verification")
						.header("Authorization", bearer(adminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"VERIFIED\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		assertEquals(admin.getId(), jdbcTemplate.queryForObject(
				"SELECT verified_by FROM feedconnect.user_profiles WHERE user_id = ?",
				UUID.class,
				ngo.getId()));

		mockMvc.perform(put("/api/v1/users/me/profile")
						.header("Authorization", bearer(userToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(ngoProfile().replace("Main Street", "Updated Street")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.verificationStatus").value("PENDING"));
		assertEquals(3, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.profile_verification_events WHERE user_id = ?",
				Integer.class,
				ngo.getId()));
	}

	@Test
	void adminsCanDeactivateAndReactivateAccountsAndTokensAreRevoked() throws Exception {
		User provider = createUser(UserRole.FOOD_PROVIDER);
		User admin = createUser(UserRole.ADMIN);
		String providerAccessToken = accessToken(provider);
		String providerRefreshToken = jwtTokenService.issueTokens(provider).refreshToken();
		String adminToken = accessToken(admin);

		mockMvc.perform(patch("/api/v1/admin/users/" + provider.getId() + "/status")
						.header("Authorization", bearer(adminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"DISABLED\",\"reason\":\"Requested review\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DISABLED"));

		mockMvc.perform(get("/api/v1/users/me/profile")
						.header("Authorization", bearer(providerAccessToken)))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(postRefresh(providerRefreshToken))
				.andExpect(status().isUnauthorized());
		assertEquals(2, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.refresh_tokens WHERE user_id = ? AND revoked_at IS NOT NULL",
				Integer.class,
				provider.getId()));

		mockMvc.perform(patch("/api/v1/admin/users/" + provider.getId() + "/status")
						.header("Authorization", bearer(adminToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"ACTIVE\",\"reason\":\"Review completed\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));
		assertEquals(2, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.account_status_events WHERE user_id = ?",
				Integer.class,
				provider.getId()));
	}

	@Test
	void migrationCreatesProfileConstraintsAndVerificationHistory() {
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.flyway_schema_history WHERE version = '4' AND success",
				Integer.class));
		assertEquals(6, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM information_schema.tables WHERE table_schema = 'feedconnect' "
						+ "AND table_name IN ('user_profiles', 'provider_profiles', 'recipient_profiles', "
						+ "'delivery_partner_profiles', 'profile_verification_events', 'account_status_events')",
				Integer.class));
	}

	private User createUser(UserRole role) {
		String email = "phase3-" + UUID.randomUUID() + "@example.org";
		testEmails.add(email);
		return userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode("ProfileTestPassword!2026"),
				role));
	}

	private String accessToken(User user) {
		return jwtTokenService.issueTokens(user).accessToken();
	}

	private String providerProfile(String organizationName, String providerType) {
		return "{\"contactName\":\"Provider Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\",\"latitude\":12.5,\"longitude\":77.2,"
				+ "\"provider\":{\"organizationName\":\"" + organizationName
				+ "\",\"providerType\":\"" + providerType + "\"}}";
	}

	private String ngoProfile() {
		return "{\"contactName\":\"NGO Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\","
				+ "\"recipient\":{\"organizationName\":\"Animal Care NGO\",\"animalCategories\":\"Dogs\","
				+ "\"foodRequirements\":\"Review required\",\"capacity\":25,\"capacityUnit\":\"kg\","
				+ "\"availability\":\"Weekdays\"}}";
	}

	private String feederProfile(String organizationName) {
		String organization = organizationName == null ? "" : organizationName;
		return "{\"contactName\":\"Feeder Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Feeding Site 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\","
				+ "\"recipient\":{\"organizationName\":\"" + organization
				+ "\",\"animalCategories\":\"Dogs\",\"foodRequirements\":\"Review required\","
				+ "\"capacity\":5,\"capacityUnit\":\"kg\",\"availability\":\"Daily\"}}";
	}

	private String deliveryProfile() {
		return "{\"contactName\":\"Volunteer Contact\",\"phoneNumber\":\"+1 555 123 4567\","
				+ "\"addressLine1\":\"Main Street 1\",\"city\":\"Test City\",\"region\":\"Test Region\","
				+ "\"postalCode\":\"12345\",\"countryCode\":\"US\","
				+ "\"deliveryPartner\":{\"partnerType\":\"VOLUNTEER\","
				+ "\"transportMode\":\"Bicycle\",\"availability\":\"Weekends\"}}";
	}

	private org.springframework.test.web.servlet.RequestBuilder postRefresh(String token) {
		return org.springframework.test.web.servlet.request.MockMvcRequestBuilders
				.post("/api/v1/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"" + token + "\"}");
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}
}
