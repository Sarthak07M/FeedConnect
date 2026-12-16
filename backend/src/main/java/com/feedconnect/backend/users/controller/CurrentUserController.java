package com.feedconnect.backend.users.controller;

import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.dto.UserResponse;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class CurrentUserController {

	private final UserRepository userRepository;

	public CurrentUserController(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@GetMapping("/me")
	UserResponse currentUser(@AuthenticationPrincipal Jwt jwt) {
		try {
			UUID userId = UUID.fromString(jwt.getSubject());
			return userRepository.findById(userId)
					.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
					.map(UserResponse::from)
					.orElseThrow(this::unauthorized);
		} catch (IllegalArgumentException exception) {
			throw unauthorized();
		}
	}

	private ApiException unauthorized() {
		return new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid.");
	}
}
