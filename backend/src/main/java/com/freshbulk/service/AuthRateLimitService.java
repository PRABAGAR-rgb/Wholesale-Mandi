package com.freshbulk.service;

import com.freshbulk.entity.AuthRateLimit;
import com.freshbulk.exception.RateLimitExceededException;
import com.freshbulk.repository.AuthRateLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Persistent MySQL-backed sliding-window rate limiter for authentication endpoints.
 */
@Service
@RequiredArgsConstructor
public class AuthRateLimitService {

    private final AuthRateLimitRepository rateLimitRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void assertNotBlocked(String rateKey) {
        Instant now = Instant.now();
        rateLimitRepository.findWithLockByRateKey(rateKey).ifPresent(limit -> {
            if (limit.getBlockedUntil() != null && limit.getBlockedUntil().isAfter(now)) {
                throw new RateLimitExceededException(
                        "Too many authentication attempts. Please try again later.");
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAttemptAndCheckLimit(
            String rateKey,
            int maxAttempts,
            Duration window,
            Duration blockDuration
    ) {
        Instant now = Instant.now();
        AuthRateLimit limit = rateLimitRepository.findWithLockByRateKey(rateKey)
                .orElseGet(() -> {
                    AuthRateLimit created = new AuthRateLimit();
                    created.setRateKey(rateKey);
                    created.setWindowStartedAt(now);
                    created.setAttemptCount(0);
                    return created;
                });

        if (limit.getBlockedUntil() != null && limit.getBlockedUntil().isAfter(now)) {
            throw new RateLimitExceededException(
                    "Too many requests. Please try again later.");
        }

        if (limit.getWindowStartedAt() == null || limit.getWindowStartedAt().plus(window).isBefore(now)) {
            limit.setWindowStartedAt(now);
            limit.setAttemptCount(1);
            limit.setBlockedUntil(null);
        } else {
            int nextCount = limit.getAttemptCount() + 1;
            limit.setAttemptCount(nextCount);
            if (nextCount > maxAttempts) {
                limit.setBlockedUntil(now.plus(blockDuration));
                rateLimitRepository.save(limit);
                throw new RateLimitExceededException(
                        "Too many attempts. Your access is temporarily rate-limited.");
            }
        }

        rateLimitRepository.save(limit);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void clearLimit(String rateKey) {
        rateLimitRepository.findWithLockByRateKey(rateKey).ifPresent(limit -> {
            limit.setAttemptCount(0);
            limit.setBlockedUntil(null);
            limit.setWindowStartedAt(Instant.now());
            rateLimitRepository.save(limit);
        });
    }
}
