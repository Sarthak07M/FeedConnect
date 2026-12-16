package com.feedconnect.backend.auth.controller;

import com.feedconnect.backend.auth.dto.AuthResponse;
import com.feedconnect.backend.auth.dto.LoginRequest;
import com.feedconnect.backend.auth.dto.RefreshTokenRequest;
import com.feedconnect.backend.auth.dto.RegisterRequest;
import com.feedconnect.backend.auth.service.AuthService;
import com.feedconnect.backend.auth.service.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;
	private final JwtTokenService jwtTokenService;

	public AuthController(AuthService authService, JwtTokenService jwtTokenService) {
		this.authService = authService;
		this.jwtTokenService = jwtTokenService;
	}

	@PostMapping("/register")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		return noStore(HttpStatus.CREATED, authService.register(request));
	}

	@PostMapping("/login")
	ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
		return noStore(HttpStatus.OK, authService.login(request, servletRequest.getRemoteAddr()));
	}

	@PostMapping("/refresh")
	ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
		return noStore(HttpStatus.OK, jwtTokenService.refresh(request.refreshToken()));
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
		jwtTokenService.revoke(request.refreshToken());
		return ResponseEntity.noContent().build();
	}

	private ResponseEntity<AuthResponse> noStore(HttpStatus status, AuthResponse response) {
		return ResponseEntity.status(status)
				.cacheControl(CacheControl.noStore())
				.header(HttpHeaders.PRAGMA, "no-cache")
				.body(response);
	}
}
