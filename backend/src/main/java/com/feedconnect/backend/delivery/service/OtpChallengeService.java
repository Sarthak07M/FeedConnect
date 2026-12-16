package com.feedconnect.backend.delivery.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.feedconnect.backend.delivery.domain.OtpChallengeStatus;
import com.feedconnect.backend.delivery.domain.OtpPurpose;
import com.feedconnect.backend.delivery.dto.OtpChallengeResponse;
import com.feedconnect.backend.delivery.entity.AuditEvent;
import com.feedconnect.backend.delivery.entity.OtpChallenge;
import com.feedconnect.backend.delivery.repository.AuditEventRepository;
import com.feedconnect.backend.delivery.repository.OtpChallengeRepository;
import com.feedconnect.backend.config.JwtProperties;
import com.feedconnect.backend.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OtpChallengeService {

	private static final int OTP_LENGTH = 6;
	private static final int MAX_ATTEMPTS = 5;
	private static final int MAX_ISSUANCES_PER_HOUR = 5;
	private static final Duration CHALLENGE_TTL = Duration.ofMinutes(10);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final OtpChallengeRepository challengeRepository;
	private final AuditEventRepository auditEventRepository;
	private final Clock clock;
	private final byte[] hmacSecret;

	public OtpChallengeService(
			OtpChallengeRepository challengeRepository,
			AuditEventRepository auditEventRepository,
			Clock clock,
			Environment environment,
			JwtProperties jwtProperties,
			@Value("${feedconnect.otp.hmac-secret-base64}") String hmacSecretBase64) {
		this.challengeRepository = challengeRepository;
		this.auditEventRepository = auditEventRepository;
		this.clock = clock;
		try {
			hmacSecret = Base64.getDecoder().decode(hmacSecretBase64);
		} catch (IllegalArgumentException exception) {
			throw new IllegalStateException("OTP HMAC secret must be valid Base64.", exception);
		}
		if (hmacSecret.length < 32) {
			throw new IllegalStateException("OTP HMAC secret must decode to at least 32 bytes.");
		}
		var activeProfiles = Arrays.asList(environment.getActiveProfiles());
		boolean developmentOnly = activeProfiles.contains("development")
				&& !activeProfiles.contains("production")
				&& !activeProfiles.contains("prod");
		if (!developmentOnly) {
			byte[] jwtSecret;
			try {
				jwtSecret = Base64.getDecoder().decode(jwtProperties.secretBase64());
			} catch (IllegalArgumentException exception) {
				throw new IllegalStateException("JWT secret must be valid Base64.", exception);
			}
			if (MessageDigest.isEqual(hmacSecret, jwtSecret)) {
				throw new IllegalStateException(
						"OTP_HMAC_SECRET_BASE64 must be distinct from JWT_SECRET_BASE64 outside development.");
			}
		}
	}

	@Transactional
	public OtpChallengeResponse issue(UUID assignmentId, OtpPurpose purpose, UUID issuedBy) {
		Instant now = clock.instant();
		if (challengeRepository.countByAssignmentIdAndPurposeAndCreatedAtAfter(
				assignmentId, purpose, now.minus(Duration.ofHours(1))) >= MAX_ISSUANCES_PER_HOUR) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "otp_issue_limit",
					"Too many verification codes were issued. Try again later.");
		}
		var active = challengeRepository.findActiveForUpdate(assignmentId, purpose);
		if (active.isPresent()) {
			active.orElseThrow().expire(now);
			challengeRepository.flush();
		}

		String code = String.format(Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1_000_000));
		Instant expiresAt = now.plus(CHALLENGE_TTL);
		String digest = digest(assignmentId, purpose, expiresAt, code);
		challengeRepository.save(new OtpChallenge(
				assignmentId, purpose, digest, issuedBy, expiresAt, now));
		auditEventRepository.save(new AuditEvent(
				issuedBy,
				"DELIVERY_ASSIGNMENT",
				assignmentId,
				purpose.name() + "_OTP_ISSUED",
				null,
				OtpChallengeStatus.ACTIVE.name(),
				now));
		return new OtpChallengeResponse(code, expiresAt);
	}

	@Transactional(noRollbackFor = ApiException.class)
	public void verify(UUID assignmentId, OtpPurpose purpose, UUID actorId, String code) {
		Instant now = clock.instant();
		OtpChallenge challenge = challengeRepository.findActiveForUpdate(assignmentId, purpose)
				.orElseThrow(() -> conflict("otp_not_active",
						"No active verification code exists for this handoff."));
		if (!challenge.getExpiresAt().isAfter(now)) {
			challenge.expire(now);
			auditEventRepository.save(new AuditEvent(
					actorId,
					"DELIVERY_ASSIGNMENT",
					assignmentId,
					purpose.name() + "_OTP_EXPIRED",
					OtpChallengeStatus.ACTIVE.name(),
					OtpChallengeStatus.EXPIRED.name(),
					now));
			throw conflict("otp_expired", "The verification code has expired.");
		}

		String expected = digest(assignmentId, purpose, challenge.getExpiresAt(), code);
		if (!MessageDigest.isEqual(
				expected.getBytes(StandardCharsets.US_ASCII),
				challenge.getCodeDigest().getBytes(StandardCharsets.US_ASCII))) {
			challenge.recordFailedAttempt(now);
			String action = challenge.getStatus() == OtpChallengeStatus.LOCKED
					? purpose.name() + "_OTP_LOCKED"
					: purpose.name() + "_OTP_REJECTED";
			auditEventRepository.save(new AuditEvent(
					actorId,
					"DELIVERY_ASSIGNMENT",
					assignmentId,
					action,
					OtpChallengeStatus.ACTIVE.name(),
					challenge.getStatus().name(),
					now));
			if (challenge.getAttemptCount() >= MAX_ATTEMPTS) {
				throw conflict("otp_attempt_limit", "The verification code is locked after too many attempts.");
			}
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_otp", "The verification code is invalid.");
		}

		challenge.consume(now);
		auditEventRepository.save(new AuditEvent(
				actorId,
				"DELIVERY_ASSIGNMENT",
				assignmentId,
				purpose.name() + "_OTP_VERIFIED",
				OtpChallengeStatus.ACTIVE.name(),
				OtpChallengeStatus.CONSUMED.name(),
				now));
	}

	private String digest(UUID assignmentId, OtpPurpose purpose, Instant expiresAt, String code) {
		String value = purpose.name() + ":" + assignmentId + ":" + expiresAt.toEpochMilli() + ":" + code;
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
		} catch (java.security.GeneralSecurityException exception) {
			throw new IllegalStateException("Unable to protect the verification code.", exception);
		}
	}

	private ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}
}
