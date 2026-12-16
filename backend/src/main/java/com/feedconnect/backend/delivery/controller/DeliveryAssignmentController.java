package com.feedconnect.backend.delivery.controller;

import java.util.UUID;

import com.feedconnect.backend.delivery.domain.DeliveryAssignmentStatus;
import com.feedconnect.backend.delivery.dto.DeliveryConfirmationRequest;
import com.feedconnect.backend.delivery.dto.DeliveryAssignmentDecisionRequest;
import com.feedconnect.backend.delivery.dto.DeliveryAssignmentPage;
import com.feedconnect.backend.delivery.dto.DeliveryAssignmentResponse;
import com.feedconnect.backend.delivery.dto.DeliveryAvailabilityRequest;
import com.feedconnect.backend.delivery.dto.DeliveryAvailabilityResponse;
import com.feedconnect.backend.delivery.dto.FoodUtilizationRequest;
import com.feedconnect.backend.delivery.dto.DeliveryUtilizationResponse;
import com.feedconnect.backend.delivery.dto.OtpChallengeResponse;
import com.feedconnect.backend.delivery.dto.OtpVerificationRequest;
import com.feedconnect.backend.delivery.service.DeliveryAssignmentService;
import com.feedconnect.backend.delivery.service.DeliveryUtilizationService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryAssignmentController {

	private final DeliveryAssignmentService assignmentService;
	private final DeliveryUtilizationService utilizationService;

	public DeliveryAssignmentController(
			DeliveryAssignmentService assignmentService,
			DeliveryUtilizationService utilizationService) {
		this.assignmentService = assignmentService;
		this.utilizationService = utilizationService;
	}

	@GetMapping("/api/v1/delivery-partners/me/availability")
	DeliveryAvailabilityResponse myAvailability(@AuthenticationPrincipal Jwt jwt) {
		return assignmentService.myAvailability(userId(jwt));
	}

	@PutMapping("/api/v1/delivery-partners/me/availability")
	DeliveryAvailabilityResponse updateAvailability(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody DeliveryAvailabilityRequest request) {
		return assignmentService.updateAvailability(userId(jwt), request.available());
	}

	@GetMapping("/api/v1/delivery-partners/me/assignments/available")
	DeliveryAssignmentPage availableAssignments(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return assignmentService.availableAssignments(userId(jwt), page, size);
	}

	@GetMapping("/api/v1/delivery-partners/me/assignments")
	DeliveryAssignmentPage myAssignments(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return assignmentService.myAssignments(userId(jwt), page, size);
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/accept")
	DeliveryAssignmentResponse accept(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId) {
		return assignmentService.accept(userId(jwt), assignmentId);
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/reject")
	DeliveryAssignmentResponse reject(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody DeliveryAssignmentDecisionRequest request) {
		return assignmentService.reject(userId(jwt), assignmentId, request.reason());
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/pickup")
	DeliveryAssignmentResponse pickup(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody OtpVerificationRequest request) {
		return assignmentService.markPickedUp(userId(jwt), assignmentId, request.code());
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/delivery")
	DeliveryAssignmentResponse delivery(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody DeliveryConfirmationRequest request) {
		return assignmentService.markDelivered(userId(jwt), assignmentId, request);
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/pickup-otp")
	ResponseEntity<OtpChallengeResponse> issuePickupOtp(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(assignmentService.issuePickupOtp(userId(jwt), assignmentId));
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/delivery-otp")
	ResponseEntity<OtpChallengeResponse> issueDeliveryOtp(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(assignmentService.issueDeliveryOtp(userId(jwt), assignmentId));
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/utilization")
	DeliveryUtilizationResponse reportUtilization(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody FoodUtilizationRequest request) {
		return utilizationService.report(userId(jwt), assignmentId, request);
	}

	@PostMapping("/api/v1/delivery-assignments/{assignmentId}/fail")
	DeliveryAssignmentResponse fail(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody DeliveryAssignmentDecisionRequest request) {
		return assignmentService.markFailed(userId(jwt), assignmentId, request.reason());
	}

	@GetMapping("/api/v1/admin/delivery-assignments")
	DeliveryAssignmentPage adminAssignments(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) DeliveryAssignmentStatus status,
			@RequestParam(required = false) String search) {
		return assignmentService.adminAssignments(userId(jwt), page, size, status, search);
	}

	@PostMapping("/api/v1/admin/delivery-assignments/{assignmentId}/reassign")
	DeliveryAssignmentResponse reassign(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID assignmentId,
			@Valid @RequestBody DeliveryAssignmentDecisionRequest request) {
		return assignmentService.reassign(userId(jwt), assignmentId, request.reason());
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
