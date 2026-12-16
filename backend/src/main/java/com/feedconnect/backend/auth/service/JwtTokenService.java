package com.feedconnect.backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import com.feedconnect.backend.auth.dto.AuthResponse;
import com.feedconnect.backend.auth.entity.RefreshToken;
import com.feedconnect.backend.auth.repository.RefreshTokenRepository;
import com.feedconnect.backend.config.JwtProperties;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.dto.UserResponse;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JwtTokenService {

	private final UserRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final JwtEncoder jwtEncoder;
	private final JwtDecoder refreshJwtDecoder;
	private final JwtProperties properties;
	private final Clock clock;

	public JwtTokenService(
			UserRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			JwtEncoder jwtEncoder,
			@Qualifier("refreshJwtDecoder") JwtDecoder refreshJwtDecoder,
			JwtProperties properties,
			Clock clock) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.jwtEncoder = jwtEncoder;
		this.refreshJwtDecoder = refreshJwtDecoder;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	public AuthResponse issueTokens(User user) {
		Instant now = clock.instant();
		Instant accessExpiry = now.plus(properties.accessTokenTtl());
		Instant refreshExpiry = now.plus(properties.refreshTokenTtl());
		String accessToken = encode(user, "access", now, accessExpiry);
		String refreshToken = encode(user, "refresh", now, refreshExpiry);
		refreshTokenRepository.save(new RefreshToken(user, hash(refreshToken), refreshExpiry));
		return new AuthResponse(
				UserResponse.from(user),
				"Bearer",
				accessToken,
				accessExpiry,
				refreshToken,
				refreshExpiry);
	}

	@Transactional
	public AuthResponse refresh(String rawRefreshToken) {
		Jwt decoded = decodeRefreshToken(rawRefreshToken);
		String tokenHash = hash(rawRefreshToken);
		RefreshToken stored = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
				.orElseThrow(this::invalidToken);
		Instant now = clock.instant();
		if (stored.getRevokedAt() != null || !stored.getExpiresAt().isAfter(now)) {
			throw invalidToken();
		}
		User user = userRepository.findById(UUID.fromString(decoded.getSubject()))
				.filter(account -> account.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(this::invalidToken);
		stored.revoke(now);
		return issueTokens(user);
	}

	@Transactional
	public void revoke(String rawRefreshToken) {
		decodeRefreshToken(rawRefreshToken);
		RefreshToken stored = refreshTokenRepository.findByTokenHashForUpdate(hash(rawRefreshToken))
				.orElseThrow(this::invalidToken);
		if (stored.getRevokedAt() == null) {
			stored.revoke(clock.instant());
		}
	}

	private Jwt decodeRefreshToken(String rawToken) {
		try {
			return refreshJwtDecoder.decode(rawToken);
		} catch (JwtException | IllegalArgumentException exception) {
			throw invalidToken();
		}
	}

	private String encode(User user, String tokenType, Instant issuedAt, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(properties.issuer())
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.subject(user.getId().toString())
				.id(UUID.randomUUID().toString())
				.claim("token_type", tokenType)
				.claim("role", user.getRole().name())
				.build();
		return jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				claims)).getTokenValue();
	}

	private String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
		}
	}

	private ApiException invalidToken() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "invalid_token", "The refresh token is invalid or expired.");
	}
}
