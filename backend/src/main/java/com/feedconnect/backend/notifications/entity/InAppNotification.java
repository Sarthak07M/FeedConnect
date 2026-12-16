package com.feedconnect.backend.notifications.entity;

import java.time.Instant;
import java.util.UUID;

import com.feedconnect.backend.notifications.domain.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "notifications", schema = "feedconnect")
public class InAppNotification {

	@Id
	@UuidGenerator
	private UUID id;

	@Column(name = "recipient_user_id", nullable = false, updatable = false)
	private UUID recipientId;

	@Enumerated(EnumType.STRING)
	@Column(name = "notification_type", nullable = false, length = 40, updatable = false)
	private NotificationType type;

	@Column(nullable = false, length = 120, updatable = false)
	private String title;

	@Column(nullable = false, length = 500, updatable = false)
	private String message;

	@Column(name = "resource_type", length = 32, updatable = false)
	private String resourceType;

	@Column(name = "resource_id", updatable = false)
	private UUID resourceId;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "read_at")
	private Instant readAt;

	protected InAppNotification() {
	}

	public InAppNotification(
			UUID recipientId,
			NotificationType type,
			String title,
			String message,
			String resourceType,
			UUID resourceId,
			Instant createdAt) {
		this.recipientId = recipientId;
		this.type = type;
		this.title = title;
		this.message = message;
		this.resourceType = resourceType;
		this.resourceId = resourceId;
		this.createdAt = createdAt;
	}

	public void markRead(Instant now) {
		if (readAt == null) {
			readAt = now;
		}
	}

	public UUID getId() {
		return id;
	}

	public UUID getRecipientId() {
		return recipientId;
	}

	public NotificationType getType() {
		return type;
	}

	public String getTitle() {
		return title;
	}

	public String getMessage() {
		return message;
	}

	public String getResourceType() {
		return resourceType;
	}

	public UUID getResourceId() {
		return resourceId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getReadAt() {
		return readAt;
	}
}
