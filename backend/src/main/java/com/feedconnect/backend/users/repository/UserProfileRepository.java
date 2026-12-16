package com.feedconnect.backend.users.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.users.domain.ProfileVerificationStatus;
import com.feedconnect.backend.users.entity.UserProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select profile from UserProfile profile where profile.userId = :userId")
	Optional<UserProfile> findByUserIdForUpdate(@Param("userId") UUID userId);

	@EntityGraph(attributePaths = "user")
	Page<UserProfile> findByVerificationStatusOrderByUpdatedAtAsc(
			ProfileVerificationStatus status,
			Pageable pageable);
}
