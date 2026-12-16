package com.feedconnect.backend.config;

import java.util.Optional;

import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

class DevelopmentAdminBootstrapTest {

	private UserRepository userRepository;
	private PasswordEncoder passwordEncoder;
	private Environment environment;

	@BeforeEach
	void setUp() {
		userRepository = mock(UserRepository.class);
		passwordEncoder = mock(PasswordEncoder.class);
		environment = mock(Environment.class);
		when(environment.getActiveProfiles()).thenReturn(new String[] { "development" });
	}

	@Test
	void disabledBootstrapDoesNotAccessUsersOrRequireCredentials() {
		DevelopmentAdminBootstrap bootstrap = bootstrap(false, "", "");

		bootstrap.run(new DefaultApplicationArguments(new String[0]));

		verify(userRepository, never()).findByEmail(any());
		verify(passwordEncoder, never()).encode(any());
	}

	@Test
	void enabledBootstrapRefusesNonDevelopmentProfiles() {
		when(environment.getActiveProfiles()).thenReturn(new String[] { "production" });
		DevelopmentAdminBootstrap bootstrap = bootstrap(true, "admin@example.test", "a".repeat(20));

		assertThrows(IllegalStateException.class,
				() -> bootstrap.run(new DefaultApplicationArguments(new String[0])));
		verify(userRepository, never()).findByEmail(any());
	}

	@Test
	void createsActiveAdminWithEncodedPasswordAndNormalizedEmail() {
		when(userRepository.findByEmail("admin@example.test")).thenReturn(Optional.empty());
		when(passwordEncoder.encode("A-secure-development-password-42"))
				.thenReturn("bcrypt-hash");
		DevelopmentAdminBootstrap bootstrap = bootstrap(
				true,
				" Admin@Example.Test ",
				"A-secure-development-password-42");

		bootstrap.run(new DefaultApplicationArguments(new String[0]));

		var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
		verify(userRepository).saveAndFlush(userCaptor.capture());
		assertEquals("admin@example.test", userCaptor.getValue().getEmail());
		assertEquals(UserRole.ADMIN, userCaptor.getValue().getRole());
		assertEquals("bcrypt-hash", userCaptor.getValue().getPasswordHash());
		verify(passwordEncoder).encode("A-secure-development-password-42");
	}

	@Test
	void doesNotPromoteAnExistingNonAdminAccount() {
		when(userRepository.findByEmail("admin@example.test"))
				.thenReturn(Optional.of(new User(
						"admin@example.test",
						"existing-hash",
						UserRole.FOOD_PROVIDER)));
		DevelopmentAdminBootstrap bootstrap = bootstrap(
				true,
				"admin@example.test",
				"A-secure-development-password-42");

		assertThrows(IllegalStateException.class,
				() -> bootstrap.run(new DefaultApplicationArguments(new String[0])));
		verify(userRepository, never()).saveAndFlush(any(User.class));
		verify(passwordEncoder, never()).encode(any());
	}

	@Test
	void leavesAnExistingActiveAdminAndItsPasswordUnchanged() {
		when(userRepository.findByEmail("admin@example.test"))
				.thenReturn(Optional.of(new User(
						"admin@example.test",
						"existing-hash",
						UserRole.ADMIN)));
		DevelopmentAdminBootstrap bootstrap = bootstrap(
				true,
				"admin@example.test",
				"A-secure-development-password-42");

		bootstrap.run(new DefaultApplicationArguments(new String[0]));

		verify(userRepository, never()).saveAndFlush(any(User.class));
		verify(passwordEncoder, never()).encode(any());
	}

	@Test
	void rejectsMissingOrShortBootstrapPassword() {
		DevelopmentAdminBootstrap bootstrap = bootstrap(true, "admin@example.test", "short");

		assertThrows(IllegalStateException.class,
				() -> bootstrap.run(new DefaultApplicationArguments(new String[0])));
		verify(userRepository, never()).findByEmail(any());
	}

	private DevelopmentAdminBootstrap bootstrap(boolean enabled, String email, String password) {
		return new DevelopmentAdminBootstrap(
				userRepository,
				passwordEncoder,
				environment,
				enabled,
				email,
				password);
	}
}
