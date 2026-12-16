package com.feedconnect.backend.notifications.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.notifications.entity.InAppNotification;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<InAppNotification, UUID> {

	Page<InAppNotification> findByRecipientIdOrderByCreatedAtDescIdDesc(UUID recipientId, Pageable pageable);

	Page<InAppNotification> findByRecipientIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
			UUID recipientId,
			Pageable pageable);

	long countByRecipientIdAndReadAtIsNull(UUID recipientId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select notification from InAppNotification notification
			where notification.id = :id and notification.recipientId = :recipientId
			""")
	Optional<InAppNotification> findByIdAndRecipientIdForUpdate(
			@Param("id") UUID id,
			@Param("recipientId") UUID recipientId);
}
