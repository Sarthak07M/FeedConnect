package com.feedconnect.backend.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "feedconnect.jwt")
public record JwtProperties(
		String secretBase64,
		String issuer,
		Duration accessTokenTtl,
		Duration refreshTokenTtl) {

	public JwtProperties {
		if (secretBase64 == null || secretBase64.isBlank()) {
			throw new IllegalArgumentException("JWT_SECRET_BASE64 must be configured.");
		}
		if (issuer == null || issuer.isBlank()) {
			throw new IllegalArgumentException("JWT issuer must be configured.");
		}
		if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
			throw new IllegalArgumentException("JWT access-token lifetime must be positive.");
		}
		if (refreshTokenTtl == null || refreshTokenTtl.compareTo(accessTokenTtl) <= 0) {
			throw new IllegalArgumentException("JWT refresh-token lifetime must exceed the access-token lifetime.");
		}
	}
}
