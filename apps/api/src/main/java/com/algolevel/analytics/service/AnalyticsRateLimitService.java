package com.algolevel.analytics.service;

import com.algolevel.common.exception.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsRateLimitService {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_IP_REQUESTS_PER_MIN = 120;
    private static final int MAX_ANON_REQUESTS_PER_MIN = 120;

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, LocalWindow> localCounters = new ConcurrentHashMap<>();

    public AnalyticsRateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    public void checkLimit(String clientIp, String actorKey) {
        if (clientIp != null && !clientIp.isBlank()) {
            if (!tryConsume("rl:analytics:ip:" + clientIp, MAX_IP_REQUESTS_PER_MIN)) {
                throw new DomainException(
                        "Analytics rate limit exceeded for IP",
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMIT_EXCEEDED");
            }
        }
        if (actorKey != null && !actorKey.isBlank()) {
            if (!tryConsume("rl:analytics:actor:" + actorKey, MAX_ANON_REQUESTS_PER_MIN)) {
                throw new DomainException(
                        "Analytics rate limit exceeded for actor",
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMIT_EXCEEDED");
            }
        }
    }

    private boolean tryConsume(String key, int maxRequests) {
        if (redisTemplate != null) {
            try {
                Long count = redisTemplate.opsForValue().increment(key);
                if (count != null && count == 1L) {
                    redisTemplate.expire(key, WINDOW);
                }
                return count == null || count <= maxRequests;
            } catch (RuntimeException ignored) {
                // Fail open to local window if Redis is unavailable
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
