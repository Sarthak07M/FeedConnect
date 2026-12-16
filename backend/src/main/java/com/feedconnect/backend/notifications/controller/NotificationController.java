package com.feedconnect.backend.notifications.controller;

import java.util.UUID;

import com.feedconnect.backend.notifications.dto.NotificationPage;
import com.feedconnect.backend.notifications.dto.NotificationResponse;
import com.feedconnect.backend.notifications.dto.UnreadNotificationCount;
import com.feedconnect.backend.notifications.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

	private final NotificationService notificationService;

	public NotificationController(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@GetMapping
	NotificationPage list(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "false") boolean unreadOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return notificationService.list(userId(jwt), unreadOnly, page, size);
	}

	@GetMapping("/unread-count")
	UnreadNotificationCount unreadCount(@AuthenticationPrincipal Jwt jwt) {
		return notificationService.unreadCount(userId(jwt));
	}

	@PatchMapping("/{notificationId}/read")
	NotificationResponse markRead(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable UUID notificationId) {
		return notificationService.markRead(userId(jwt), notificationId);
	}

	private UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
