package com.feedconnect.backend.users.repository;

import java.util.UUID;

import com.feedconnect.backend.users.entity.AccountStatusEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountStatusEventRepository extends JpaRepository<AccountStatusEvent, UUID> {
}
