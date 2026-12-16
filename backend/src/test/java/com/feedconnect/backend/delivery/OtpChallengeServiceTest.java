package com.feedconnect.backend.delivery;

import java.time.Clock;
import java.time.Duration;

import com.feedconnect.backend.config.JwtProperties;
import com.feedconnect.backend.delivery.repository.AuditEventRepository;
import com.feedconnect.backend.delivery.repository.OtpChallengeRepository;
import com.feedconnect.backend.delivery.service.OtpChallengeService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class OtpChallengeServiceTest {

	private static final String JWT_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
	private static final String OTP_SECRET = "YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODk=";

	@Test
	void rejectsReusingJwtSecretForOtpOutsideDevelopment() {
		assertThrows(IllegalStateException.class, () -> createService("production", JWT_SECRET, JWT_SECRET));
	}

	@Test
	void allowsDistinctOtpSecretOutsideDevelopment() {
		assertDoesNotThrow(() -> createService("production", JWT_SECRET, OTP_SECRET));
	}

	private OtpChallengeService createService(
			String profile,
			String jwtSecret,
			String otpSecret) {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles(profile);
		return new OtpChallengeService(
				mock(OtpChallengeRepository.class),
				mock(AuditEventRepository.class),
				Clock.systemUTC(),
				environment,
				new JwtProperties(jwtSecret, "feedconnect", Duration.ofMinutes(15), Duration.ofDays(30)),
				otpSecret);
	}
}
