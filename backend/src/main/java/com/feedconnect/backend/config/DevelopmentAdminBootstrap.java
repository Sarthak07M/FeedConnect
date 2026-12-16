package com.feedconnect.backend.config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;

@Component
public class DevelopmentAdminBootstrap implements ApplicationRunner {

	private static final Logger LOGGER = LoggerFactory.getLogger(DevelopmentAdminBootstrap.class);
	private static final int MIN_PASSWORD_LENGTH = 20;
	private static final int MAX_BCRYPT_BYTES = 72;
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final Environment environment;
	private final boolean enabled;
	private final String configuredEmail;
	private final String configuredPassword;

	public DevelopmentAdminBootstrap(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			Environment environment,
			@Value("${feedconnect.dev-admin-bootstrap.enabled:false}") boolean enabled,
			@Value("${feedconnect.dev-admin-bootstrap.email:}") String configuredEmail,
			@Value("${feedconnect.dev-admin-bootstrap.password:}") String configuredPassword) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.environment = environment;
		this.enabled = enabled;
		this.configuredEmail = configuredEmail;
		this.configuredPassword = configuredPassword;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		if (!enabled) {
			return;
		}
		if (!Arrays.asList(environment.getActiveProfiles()).contains("development")) {
			throw new IllegalStateException(
					"Development admin bootstrap can only run with the development profile.");
		}

		String email = configuredEmail.trim().toLowerCase(Locale.ROOT);
		validateCredentials(email, configuredPassword);

		userRepository.findByEmail(email).ifPresentOrElse(
				this::requireExistingActiveAdmin,
				() -> createAdmin(email, configuredPassword));
	}

	private void validateCredentials(String email, String password) {
		if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
			throw new IllegalStateException("A valid bootstrap administrator email is required.");
		}
		if (password == null
				|| password.length() < MIN_PASSWORD_LENGTH
				|| password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
			throw new IllegalStateException(
					"Bootstrap administrator password must be at least 20 characters and no more than 72 UTF-8 bytes.");
		}
	}

	private void requireExistingActiveAdmin(User existing) {
		if (existing.getRole() != UserRole.ADMIN || existing.getStatus() != AccountStatus.ACTIVE) {
			throw new IllegalStateException(
					"Bootstrap email belongs to a non-admin or inactive account; no account was changed.");
		}
		LOGGER.info("Development bootstrap administrator already exists; account and password were left unchanged.");
	}

	private void createAdmin(String email, String password) {
		userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode(password),
				UserRole.ADMIN));
		LOGGER.info("Created development bootstrap administrator account.");
	}
}
