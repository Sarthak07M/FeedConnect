package com.feedconnect.backend.users.controller;

import java.util.UUID;

import com.feedconnect.backend.users.dto.AccountStatusRequest;
import com.feedconnect.backend.users.dto.AccountStatusResponse;
import com.feedconnect.backend.users.dto.ProfileVerificationQueuePage;
import com.feedconnect.backend.users.dto.UserProfileResponse;
import com.feedconnect.backend.users.dto.VerificationDecisionRequest;
import com.feedconnect.backend.users.service.UserProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminUserProfileController {

	private final UserProfileService userProfileService;

	public AdminUserProfileController(UserProfileService userProfileService) {
		this.userProfileService = userProfileService;
	}

	@GetMapping("/profiles/pending")
	ProfileVerificationQueuePage pendingProfiles(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return userProfileService.pendingProfiles(userId(jwt), page, size);
	}

	@GetMapping("/users/{userId}/profile")
	UserProfileResponse getUserProfile(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID userId) {
		return userProfileService.getProfileForAdmin(userId(jwt), userId);
	}

	@PatchMapping("/users/{userId}/verification")
	UserProfileResponse reviewVerification(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID userId,
			@Valid @RequestBody VerificationDecisionRequest request) {
		return userProfileService.reviewVerification(userId(jwt), userId, request);
	}

	@PatchMapping("/users/{userId}/status")
	AccountStatusResponse changeAccountStatus(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID userId,
			@Valid @RequestBody AccountStatusRequest request) {
		return userProfileService.changeAccountStatus(userId(jwt), userId, request);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
