package com.feedconnect.backend.delivery.dto;

import java.time.Instant;

public record OtpChallengeResponse(String code, Instant expiresAt) {
}
