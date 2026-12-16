package com.feedconnect.backend.users.controller;

import java.util.UUID;

import com.feedconnect.backend.users.dto.UserProfileResponse;
import com.feedconnect.backend.users.dto.UserProfileUpdateRequest;
import com.feedconnect.backend.users.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/profile")
public class UserProfileController {

	private final UserProfileService userProfileService;

	public UserProfileController(UserProfileService userProfileService) {
		this.userProfileService = userProfileService;
	}

	@GetMapping
	UserProfileResponse getMyProfile(@AuthenticationPrincipal Jwt jwt) {
		return userProfileService.getMyProfile(userId(jwt));
	}

	@PutMapping
	UserProfileResponse saveMyProfile(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody UserProfileUpdateRequest request) {
		return userProfileService.saveMyProfile(userId(jwt), request);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
