package com.algolevel.auth.service;

import com.algolevel.common.exception.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, LocalWindow> localCounters = new ConcurrentHashMap<>();

    public RateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    public boolean tryConsumeIp(String action, String ipAddress, int maxRequests) {
        String key = "rl:ip:" + action + ":" + (ipAddress != null ? ipAddress : "unknown");
        return tryConsume(key, maxRequests);
    }

    public void checkAccountLimit(String action, String email, int maxRequests) {
        if (email == null || email.isBlank()) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        String key = "rl:acct:" + action + ":" + TokenHashUtil.sha256Hex(normalized);
        if (!tryConsume(key, maxRequests)) {
            throw new DomainException(
                    "Too many requests for this account; please try again shortly",
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED");
        }
    }

    public void resetLocalCountersForTest() {
        localCounters.clear();
    }

    private boolean tryConsume(String key, int maxRequests) {
        if (redisTemplate != null) {
            try {
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, WINDOW);
                }
                return count == null || count <= maxRequests;
            } catch (RuntimeException ex) {
                // Fall back to local counter if Redis is temporarily unreachable
            }
        }
        Instant now = Instant.now();
        LocalWindow window =
                localCounters.compute(
                        key,
                        (k, existing) -> {
                            if (existing == null || existing.expiresAt().isBefore(now)) {
                                return new LocalWindow(new AtomicLong(1), now.plus(WINDOW));
                            }
                            existing.count().incrementAndGet();
                            return existing;
                        });
        return window.count().get() <= maxRequests;
    }

    private record LocalWindow(AtomicLong count, Instant expiresAt) {}
}
