package com.feedconnect.backend.recipients.controller;

import java.util.List;
import java.util.UUID;

import com.feedconnect.backend.recipients.dto.RecipientRequirementResponse;
import com.feedconnect.backend.recipients.dto.RecipientRequirementsUpdateRequest;
import com.feedconnect.backend.recipients.service.RecipientRequirementService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recipients/me/requirements")
public class RecipientRequirementController {

	private final RecipientRequirementService requirementService;

	public RecipientRequirementController(RecipientRequirementService requirementService) {
		this.requirementService = requirementService;
	}

	@GetMapping
	List<RecipientRequirementResponse> getRequirements(@AuthenticationPrincipal Jwt jwt) {
		return requirementService.getRequirements(userId(jwt));
	}

	@PutMapping
	List<RecipientRequirementResponse> replaceRequirements(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody RecipientRequirementsUpdateRequest request) {
		return requirementService.replaceRequirements(userId(jwt), request);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
