package com.feedconnect.backend.auth.service;

import java.nio.charset.StandardCharsets;

import com.feedconnect.backend.auth.dto.AuthResponse;
import com.feedconnect.backend.auth.dto.LoginRequest;
import com.feedconnect.backend.auth.dto.RegisterRequest;
import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final JwtTokenService jwtTokenService;
	private final LoginRateLimiter loginRateLimiter;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			AuthenticationManager authenticationManager,
			JwtTokenService jwtTokenService,
			LoginRateLimiter loginRateLimiter) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.jwtTokenService = jwtTokenService;
		this.loginRateLimiter = loginRateLimiter;
	}

	@Transactional
	public AuthResponse register(RegisterRequest request) {
		if (request.role() == UserRole.ADMIN) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "role_not_allowed",
					"Administrator accounts cannot be self-registered.");
		}
		if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_password",
					"Password must be no more than 72 UTF-8 bytes.");
		}
		String email = normalizeEmail(request.email());
		if (userRepository.existsByEmail(email)) {
			throw emailConflict();
		}
		User user = userRepository.saveAndFlush(new User(
				email,
				passwordEncoder.encode(request.password()),
				request.role()));
		return jwtTokenService.issueTokens(user);
	}

	@Transactional
	public AuthResponse login(LoginRequest request, String remoteAddress) {
		loginRateLimiter.checkAllowed(remoteAddress);
		String email = normalizeEmail(request.email());
		String submittedPassword = request.password().getBytes(StandardCharsets.UTF_8).length <= 72
				? request.password()
				: "invalid-password";
		try {
			authenticationManager.authenticate(
					new UsernamePasswordAuthenticationToken(email, submittedPassword));
		} catch (BadCredentialsException | DisabledException exception) {
			loginRateLimiter.recordFailure(remoteAddress);
			throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials",
					"Email or password is incorrect.");
		}
		User user = userRepository.findByEmail(email).orElseThrow(() -> new ApiException(
				HttpStatus.UNAUTHORIZED, "invalid_credentials", "Email or password is incorrect."));
		loginRateLimiter.recordSuccess(remoteAddress);
		return jwtTokenService.issueTokens(user);
	}

	private String normalizeEmail(String email) {
		return email.trim().toLowerCase(java.util.Locale.ROOT);
	}

	private ApiException emailConflict() {
		return new ApiException(HttpStatus.CONFLICT, "email_in_use", "An account with this email already exists.");
	}
}
