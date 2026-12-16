package com.feedconnect.backend.users.dto;

import java.util.UUID;

import com.feedconnect.backend.users.domain.AccountStatus;

public record AccountStatusResponse(UUID userId, AccountStatus status) {
}
