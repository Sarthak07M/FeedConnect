package com.feedconnect.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import com.feedconnect.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class LoginRateLimiter {

	private static final int MAX_ATTEMPTS = 5;
	private static final int MAX_TRACKED_ADDRESSES = 10_000;
	private static final Duration WINDOW = Duration.ofMinutes(15);

	private final Clock clock;
	private final Map<String, AttemptWindow> attemptsByAddress = new LinkedHashMap<>();

	public LoginRateLimiter(Clock clock) {
		this.clock = clock;
	}

	public synchronized void checkAllowed(String address) {
		AttemptWindow window = attemptsByAddress.get(address);
		if (window == null || expired(window)) {
			attemptsByAddress.remove(address);
			return;
		}
		if (window.failures() >= MAX_ATTEMPTS) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "login_rate_limited",
					"Too many failed sign-in attempts. Try again later.");
		}
	}

	public synchronized void recordFailure(String address) {
		Instant now = clock.instant();
		removeExpired(now);
		AttemptWindow current = attemptsByAddress.get(address);
		if (current == null || !current.expiresAt().isAfter(now)) {
			if (attemptsByAddress.size() >= MAX_TRACKED_ADDRESSES) {
				attemptsByAddress.remove(attemptsByAddress.keySet().iterator().next());
			}
			attemptsByAddress.put(address, new AttemptWindow(1, now.plus(WINDOW)));
			return;
		}
		attemptsByAddress.put(address, new AttemptWindow(current.failures() + 1, current.expiresAt()));
	}

	public synchronized void recordSuccess(String address) {
		attemptsByAddress.remove(address);
	}

	private boolean expired(AttemptWindow window) {
		return !window.expiresAt().isAfter(clock.instant());
	}

	private void removeExpired(Instant now) {
		Iterator<AttemptWindow> iterator = attemptsByAddress.values().iterator();
		while (iterator.hasNext()) {
			if (!iterator.next().expiresAt().isAfter(now)) {
				iterator.remove();
			}
		}
	}

	private record AttemptWindow(int failures, Instant expiresAt) {
	}
}
