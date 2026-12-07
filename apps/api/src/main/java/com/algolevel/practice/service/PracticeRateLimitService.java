package com.algolevel.practice.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.ProgressActor;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PracticeRateLimitService {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_SUBMITS_PER_MINUTE = 10;

    private final StringRedisTemplate redisTemplate;
    private final ConcurrentHashMap<String, LocalWindow> localCounters = new ConcurrentHashMap<>();

    public PracticeRateLimitService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    public void checkSubmitLimit(ProgressActor actor) {
        String actorKey =
                actor.isAuthenticated()
                        ? "user:" + actor.userId()
                        : "anon:" + actor.anonymousId();
        String key = "rl:practice:submit:" + actorKey;
        if (!tryConsume(key, MAX_SUBMITS_PER_MINUTE)) {
            throw new DomainException(
                    "Too many practice submissions; please wait a moment and try again",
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
                // Fall back to local window if Redis is unavailable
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
