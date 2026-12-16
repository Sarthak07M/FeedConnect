package com.feedconnect.backend.auth;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.auth.service.JwtTokenService;
import com.feedconnect.backend.users.domain.AccountStatus;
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
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@TestPropertySource(properties = {
		"feedconnect.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"feedconnect.otp.hmac-secret-base64=YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODk="
})
class AuthenticationIntegrationTest {

	private static final String PASSWORD = "CorrectHorseBattery!2026";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtEncoder jwtEncoder;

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
	void registersWithHashedPasswordAndReturnsTokensForAllowedRole() throws Exception {
		String email = newEmail();
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registerBody(email, "FOOD_PROVIDER")))
				.andExpect(status().isCreated())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.user.email").value(email))
				.andExpect(jsonPath("$.user.role").value("FOOD_PROVIDER"))
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andExpect(jsonPath("$.user.passwordHash").doesNotExist())
				.andReturn();

		User user = userRepository.findByEmail(email).orElseThrow();
		org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches(PASSWORD, user.getPasswordHash()));
		org.junit.jupiter.api.Assertions.assertNotEquals(PASSWORD, user.getPasswordHash());
		org.junit.jupiter.api.Assertions.assertEquals("ACTIVE", user.getStatus().name());
		org.junit.jupiter.api.Assertions.assertNotNull(user.getCreatedAt());
		org.junit.jupiter.api.Assertions.assertNotNull(user.getUpdatedAt());
		org.junit.jupiter.api.Assertions.assertEquals(0, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.refresh_tokens WHERE token_hash = ?",
				Integer.class,
				json(result, "refreshToken")));
		org.junit.jupiter.api.Assertions.assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.refresh_tokens WHERE user_id = ? AND length(token_hash) = 64",
				Integer.class,
				user.getId()));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email.toUpperCase(java.util.Locale.ROOT), PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.user.role").value("FOOD_PROVIDER"));

		String accessToken = json(result, "accessToken");
		mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(accessToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void rejectsAdministratorSelfRegistration() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registerBody(newEmail(), "ADMIN")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("role_not_allowed"));
	}

	@Test
	void rejectsInvalidRegistrationInput() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"not-an-email\",\"password\":\"short\",\"role\":\"FOOD_PROVIDER\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("validation_failed"))
				.andExpect(jsonPath("$.fieldErrors.email").exists())
				.andExpect(jsonPath("$.fieldErrors.password").exists());
	}

	@Test
	void duplicateEmailIsCaseInsensitiveConflict() throws Exception {
		String email = newEmail();
		register(email, "INDIVIDUAL_FEEDER");

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registerBody(email.toUpperCase(java.util.Locale.ROOT), "INDIVIDUAL_FEEDER")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("email_in_use"));
	}

	@Test
	void loginRejectsInvalidCredentialsAndEnforcesRateLimit() throws Exception {
		String email = newEmail();
		register(email, "DELIVERY_PARTNER");
		String remoteAddress = "198.51.100." + (10 + testEmails.size());

		for (int attempt = 0; attempt < 5; attempt++) {
			mockMvc.perform(post("/api/v1/auth/login")
							.with(request -> {
								request.setRemoteAddr(remoteAddress);
								return request;
							})
							.contentType(MediaType.APPLICATION_JSON)
							.content(loginBody(email, "wrong-password")))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.message").value("Email or password is incorrect."));
		}
		mockMvc.perform(post("/api/v1/auth/login")
						.with(request -> {
							request.setRemoteAddr(remoteAddress);
							return request;
						})
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, "wrong-password")))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("login_rate_limited"));
	}

	@Test
	void refreshRotatesTokenAndLogoutRevokesIt() throws Exception {
		MvcResult registered = register(newEmail(), "ANIMAL_NGO");
		String originalRefreshToken = json(registered, "refreshToken");

		mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(originalRefreshToken)))
				.andExpect(status().isUnauthorized());

		MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(tokenBody(originalRefreshToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty())
				.andReturn();
		String rotatedRefreshToken = json(refreshed, "refreshToken");

		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(tokenBody(originalRefreshToken)))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/logout")
						.contentType(MediaType.APPLICATION_JSON)
						.content(tokenBody(rotatedRefreshToken)))
				.andExpect(status().isNoContent());
		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(tokenBody(rotatedRefreshToken)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void rejectsInvalidAndExpiredAccessTokens() throws Exception {
		mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer("not-a-jwt")))
				.andExpect(status().isUnauthorized());

		User user = userRepository.saveAndFlush(new User(
				newEmail(),
				passwordEncoder.encode(PASSWORD),
				UserRole.FOOD_PROVIDER));
		String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				JwtClaimsSet.builder()
						.issuer("feedconnect")
						.subject(user.getId().toString())
						.issuedAt(Instant.now().minusSeconds(120))
						.expiresAt(Instant.now().minusSeconds(60))
						.claim("token_type", "access")
						.claim("role", "FOOD_PROVIDER")
						.build())).getTokenValue();

		mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(expiredToken)))
				.andExpect(status().isUnauthorized());

		String expiredRefreshToken = jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				JwtClaimsSet.builder()
						.issuer("feedconnect")
						.subject(user.getId().toString())
						.issuedAt(Instant.now().minusSeconds(120))
						.expiresAt(Instant.now().minusSeconds(60))
						.claim("token_type", "refresh")
						.claim("role", "FOOD_PROVIDER")
						.build())).getTokenValue();
		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(tokenBody(expiredRefreshToken)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void deactivatedAccountsCannotUsePreviouslyIssuedAccessTokens() throws Exception {
		MvcResult registered = register(newEmail(), "FOOD_PROVIDER");
		String accessToken = json(registered, "accessToken");
		User user = userRepository.findByEmail(testEmails.get(testEmails.size() - 1)).orElseThrow();
		user.changeStatus(AccountStatus.DISABLED);
		userRepository.saveAndFlush(user);

		mockMvc.perform(get("/api/v1/notifications/unread-count")
						.header("Authorization", bearer(accessToken)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void restrictsAdminRoutesByRoleAndRejectsUnauthenticatedRequests() throws Exception {
		MvcResult registration = register(newEmail(), "FOOD_PROVIDER");
		String providerToken = json(registration, "accessToken");
		mockMvc.perform(get("/api/v1/admin/probe").header("Authorization", bearer(providerToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("forbidden"));
		mockMvc.perform(post("/api/v1/users/me/role")
						.header("Authorization", bearer(providerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"role\":\"ADMIN\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/v1/admin/probe"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("unauthorized"));

		User admin = userRepository.saveAndFlush(new User(
				newEmail(),
				passwordEncoder.encode(PASSWORD),
				UserRole.ADMIN));
		String adminToken = jwtTokenService.issueTokens(admin).accessToken();
		mockMvc.perform(get("/api/v1/admin/probe").header("Authorization", bearer(adminToken)))
				.andExpect(status().isNotFound());
	}

	@Test
	void flywayCreatedAuthenticationTablesAndAppliedRefreshHashCorrection() {
		Integer authenticationMigrationCount = jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.flyway_schema_history WHERE version = '2' AND success",
				Integer.class);
		Integer refreshHashCorrectionCount = jdbcTemplate.queryForObject(
				"SELECT count(*) FROM feedconnect.flyway_schema_history WHERE version = '3' AND success",
				Integer.class);
		Integer userTableCount = jdbcTemplate.queryForObject(
				"SELECT count(*) FROM information_schema.tables "
						+ "WHERE table_schema = 'feedconnect' AND table_name IN ('users', 'refresh_tokens')",
				Integer.class);

		org.junit.jupiter.api.Assertions.assertEquals(1, authenticationMigrationCount);
		org.junit.jupiter.api.Assertions.assertEquals(1, refreshHashCorrectionCount);
		org.junit.jupiter.api.Assertions.assertEquals(2, userTableCount);
	}

	private MvcResult register(String email, String role) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registerBody(email, role)))
				.andExpect(status().isCreated())
				.andReturn();
	}

	private String newEmail() {
		String email = "phase2-" + UUID.randomUUID() + "@example.org";
		testEmails.add(email);
		return email;
	}

	private String registerBody(String email, String role) {
		return "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"role\":\"" + role + "\"}";
	}

	private String loginBody(String email, String password) {
		return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
	}

	private String tokenBody(String token) {
		return "{\"refreshToken\":\"" + token + "\"}";
	}

	private String json(MvcResult result, String property) throws Exception {
		return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$." + property);
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}
}
