package com.feedconnect.backend.notifications.service;

import java.time.Clock;
import java.util.UUID;

import com.feedconnect.backend.exception.ApiException;
import com.feedconnect.backend.notifications.domain.NotificationType;
import com.feedconnect.backend.notifications.dto.NotificationPage;
import com.feedconnect.backend.notifications.dto.NotificationResponse;
import com.feedconnect.backend.notifications.dto.UnreadNotificationCount;
import com.feedconnect.backend.notifications.entity.InAppNotification;
import com.feedconnect.backend.notifications.repository.NotificationRepository;
import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

	private static final int MAX_PAGE_SIZE = 50;

	private final NotificationRepository notificationRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	public NotificationService(
			NotificationRepository notificationRepository,
			UserRepository userRepository,
			Clock clock) {
		this.notificationRepository = notificationRepository;
		this.userRepository = userRepository;
		this.clock = clock;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void create(
			UUID recipientId,
			NotificationType type,
			String title,
			String message,
			String resourceType,
			UUID resourceId) {
		notificationRepository.save(new InAppNotification(
				recipientId, type, title, message, resourceType, resourceId, clock.instant()));
	}

	@Transactional(readOnly = true)
	public NotificationPage list(UUID userId, boolean unreadOnly, int page, int size) {
		requireActiveUser(userId);
		validatePage(page, size);
		Page<InAppNotification> results = unreadOnly
				? notificationRepository.findByRecipientIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
						userId, PageRequest.of(page, size))
				: notificationRepository.findByRecipientIdOrderByCreatedAtDescIdDesc(
						userId, PageRequest.of(page, size));
		return new NotificationPage(
				results.getContent().stream().map(this::response).toList(),
				results.getNumber(),
				results.getSize(),
				results.getTotalElements(),
				results.getTotalPages(),
				results.isLast());
	}

	@Transactional(readOnly = true)
	public UnreadNotificationCount unreadCount(UUID userId) {
		requireActiveUser(userId);
		return new UnreadNotificationCount(notificationRepository.countByRecipientIdAndReadAtIsNull(userId));
	}

	@Transactional
	public NotificationResponse markRead(UUID userId, UUID notificationId) {
		requireActiveUser(userId);
		InAppNotification notification = notificationRepository
				.findByIdAndRecipientIdForUpdate(notificationId, userId)
				.orElseThrow(this::notificationNotFound);
		notification.markRead(clock.instant());
		return response(notification);
	}

	private NotificationResponse response(InAppNotification notification) {
		return new NotificationResponse(
				notification.getId(),
				notification.getType(),
				notification.getTitle(),
				notification.getMessage(),
				notification.getResourceType(),
				notification.getResourceId(),
				notification.getCreatedAt(),
				notification.getReadAt());
	}

	private void requireActiveUser(UUID userId) {
		userRepository.findById(userId)
				.filter(user -> user.getStatus() == AccountStatus.ACTIVE)
				.orElseThrow(() -> new ApiException(
						HttpStatus.UNAUTHORIZED, "unauthorized", "Authentication is required or invalid."));
	}

	private void validatePage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(
					HttpStatus.BAD_REQUEST, "invalid_page", "Page must be non-negative and size must be 1 to 50.");
		}
	}

	private ApiException notificationNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "notification_not_found", "The notification was not found.");
	}
}
