package com.feedconnect.backend.config;

import java.util.Base64;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfiguration {

	@Bean
	SecretKey jwtSecretKey(JwtProperties properties) {
		byte[] keyBytes;
		try {
			keyBytes = Base64.getDecoder().decode(properties.secretBase64());
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("JWT_SECRET_BASE64 must be valid Base64.", exception);
		}
		if (keyBytes.length < 32) {
			throw new IllegalArgumentException("JWT_SECRET_BASE64 must decode to at least 32 bytes.");
		}
		return new SecretKeySpec(keyBytes, "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
	}

	@Bean("accessJwtDecoder")
	JwtDecoder accessJwtDecoder(
			SecretKey jwtSecretKey,
			JwtProperties properties,
			UserRepository userRepository) {
		return jwtDecoder(
				jwtSecretKey,
				properties,
				"access",
				activeAccountValidator(userRepository));
	}

	@Bean("refreshJwtDecoder")
	JwtDecoder refreshJwtDecoder(SecretKey jwtSecretKey, JwtProperties properties) {
		return jwtDecoder(jwtSecretKey, properties, "refresh");
	}

	private JwtDecoder jwtDecoder(SecretKey key, JwtProperties properties, String tokenType) {
		return jwtDecoder(key, properties, tokenType, jwt ->
				org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success());
	}

	private JwtDecoder jwtDecoder(
			SecretKey key,
			JwtProperties properties,
			String tokenType,
			OAuth2TokenValidator<Jwt> additionalValidator) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
		OAuth2TokenValidator<Jwt> typeValidator = jwt -> tokenType.equals(jwt.getClaimAsString("token_type"))
				? org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success()
				: org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
						new OAuth2Error("invalid_token", "Invalid token type.", null));
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				JwtValidators.createDefaultWithIssuer(properties.issuer()),
				typeValidator,
				additionalValidator));
		return decoder;
	}

	private OAuth2TokenValidator<Jwt> activeAccountValidator(UserRepository userRepository) {
		return jwt -> {
			try {
				UUID userId = UUID.fromString(jwt.getSubject());
				UserRole role = UserRole.valueOf(jwt.getClaimAsString("role"));
				if (userRepository.existsByIdAndStatusAndRole(userId, AccountStatus.ACTIVE, role)) {
					return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
				}
			} catch (IllegalArgumentException | NullPointerException exception) {
				return invalidToken();
			}
			return invalidToken();
		};
	}

	private org.springframework.security.oauth2.core.OAuth2TokenValidatorResult invalidToken() {
		return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
				new OAuth2Error("invalid_token", "The account is inactive or its role has changed.", null));
	}
}
