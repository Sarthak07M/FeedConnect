package com.feedconnect.backend.users.repository;

import java.util.Optional;
import java.util.UUID;

import com.feedconnect.backend.users.domain.AccountStatus;
import com.feedconnect.backend.users.domain.UserRole;
import com.feedconnect.backend.users.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, UUID> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByIdAndStatusAndRole(UUID id, AccountStatus status, UserRole role);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select account from User account where account.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") UUID id);
}
