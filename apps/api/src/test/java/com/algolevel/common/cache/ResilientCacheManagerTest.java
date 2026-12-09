package com.algolevel.common.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.content.dto.PracticeProblemPublicSummary;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.support.NoOpCache;
import org.springframework.dao.QueryTimeoutException;

class ResilientCacheManagerTest {

    @Test
    void tracksHitsMissesEvictionsAndRespectsFeatureFlag() {
        FeatureFlagProperties flags = new FeatureFlagProperties();
        flags.getFeatures().put("cache.enabled", false);

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ResilientCacheManager manager =
                new ResilientCacheManager(
                        new ConcurrentMapCacheManager("content:worlds"),
                        flags,
                        3,
                        Duration.ofSeconds(15),
                        Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC),
                        registry);

        // Disabled -> NoOpCache
        assertThat(manager.getCache("content:worlds")).isInstanceOf(NoOpCache.class);

        // Enabled -> miss then hit
        flags.getFeatures().put("cache.enabled", true);
        Cache cache = manager.getCache("content:worlds");
        assertThat(cache.get("all")).isNull();
        cache.put("all", List.of("dsa", "daa"));
        assertThat(cache.get("all")).isNotNull();

        cache.evict("all");
        assertThat(registry.counter("algolevel.cache.misses", "cache", "content:worlds").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("algolevel.cache.hits", "cache", "content:worlds").count())
                .isEqualTo(1.0);
        assertThat(registry.counter("algolevel.cache.evictions", "cache", "content:worlds").count())
                .isEqualTo(1.0);
        assertThat(registry.get("algolevel.cache.hit.ratio").gauge().value()).isEqualTo(0.5);
    }

    @Test
    void failsOpenOnTimeoutAndOpensCircuitBreakerAfterThreshold() {
        FeatureFlagProperties flags = new FeatureFlagProperties();
        flags.getFeatures().put("cache.enabled", true);

        Cache brokenCache =
                new Cache() {
                    @Override
                    public String getName() {
                        return "content:algorithm";
                    }

                    @Override
                    public Object getNativeCache() {
                        return this;
                    }

                    @Override
                    public ValueWrapper get(Object key) {
                        throw new QueryTimeoutException("Redis command timed out after 200ms");
                    }

                    @Override
                    public <T> T get(Object key, Class<T> type) {
                        throw new QueryTimeoutException("Redis command timed out after 200ms");
                    }

                    @Override
                    public <T> T get(Object key, Callable<T> valueLoader) {
                        throw new QueryTimeoutException("Redis command timed out after 200ms");
                    }

                    @Override
                    public void put(Object key, Object value) {
                        throw new QueryTimeoutException("Redis command timed out after 200ms");
                    }

                    @Override
                    public void evict(Object key) {}

                    @Override
                    public void clear() {}
                };

        CacheManager brokenDelegate =
                new CacheManager() {
                    @Override
                    public Cache getCache(String name) {
                        return brokenCache;
                    }

                    @Override
                    public java.util.Collection<String> getCacheNames() {
                        return List.of("content:algorithm");
                    }
                };

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ResilientCacheManager manager =
                new ResilientCacheManager(
                        brokenDelegate,
                        flags,
                        3,
                        Duration.ofSeconds(15),
                        Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC),
                        registry);

        for (int i = 0; i < 3; i++) {
            String value =
                    manager.getCache("content:algorithm")
                            .get("binary-search:v" + i, () -> "from-db");
            assertThat(value).isEqualTo("from-db");
        }
        assertThat(manager.isCircuitOpen()).isTrue();
        assertThat(manager.getCache("content:algorithm")).isInstanceOf(NoOpCache.class);
        assertThat(registry.counter("algolevel.cache.errors", "cache", "content:algorithm").count())
                .isGreaterThanOrEqualTo(3.0);
    }

    @Test
    void cachedPublicPracticeSummaryNeverContainsHiddenTestsOrAnswers() throws Exception {
        PracticeProblemPublicSummary summary =
                new PracticeProblemPublicSummary(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "binary-search",
                        "binary-search-exact",
                        "Classic Binary Search",
                        "easy",
                        1);
        String json = new ObjectMapper().writeValueAsString(summary);
        assertThat(json).doesNotContain("is_hidden");
        assertThat(json).doesNotContain("expected_output");
        assertThat(json).doesNotContain("correct_option_key");
        assertThat(json).doesNotContain("reference_solution");
    }

    @Test
    void l1ServesHitWithoutCallingDelegateAndEvictionClearsL1() {
        FeatureFlagProperties flags = new FeatureFlagProperties();
        flags.getFeatures().put("cache.enabled", true);

        java.util.concurrent.atomic.AtomicInteger delegateGets =
                new java.util.concurrent.atomic.AtomicInteger(0);
        CacheManager countingDelegate =
                new CacheManager() {
                    private final CacheManager inner =
                            new ConcurrentMapCacheManager("content:worlds");

                    @Override
                    public Cache getCache(String name) {
                        Cache target = inner.getCache(name);
                        return new Cache() {
                            @Override
                            public String getName() {
                                return name;
                            }

                            @Override
                            public Object getNativeCache() {
                                return target.getNativeCache();
                            }

                            @Override
                            public ValueWrapper get(Object key) {
                                delegateGets.incrementAndGet();
                                return target.get(key);
                            }

                            @Override
                            public <T> T get(Object key, Class<T> type) {
                                delegateGets.incrementAndGet();
                                return target.get(key, type);
                            }

                            @Override
                            public <T> T get(Object key, Callable<T> valueLoader) {
                                return target.get(key, valueLoader);
                            }

                            @Override
                            public void put(Object key, Object value) {
                                target.put(key, value);
                            }

                            @Override
                            public void evict(Object key) {
                                target.evict(key);
                            }

                            @Override
                            public void clear() {
                                target.clear();
                            }
                        };
                    }

                    @Override
                    public java.util.Collection<String> getCacheNames() {
                        return List.of("content:worlds");
                    }
                };

        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ResilientCacheManager manager =
                new ResilientCacheManager(
                        countingDelegate,
                        flags,
                        3,
                        Duration.ofSeconds(15),
                        Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC),
                        registry);

        Cache cache = manager.getCache("content:worlds");
        String first = cache.get("all", () -> "worlds-payload");
        assertThat(first).isEqualTo("worlds-payload");
        assertThat(delegateGets.get()).isEqualTo(1);

        // Second get should hit L1 in-process without calling Redis delegate
        String second = cache.get("all", () -> "should-not-load");
        assertThat(second).isEqualTo("worlds-payload");
        assertThat(delegateGets.get()).isEqualTo(1);

        // Eviction clears L1 so next get calls delegate again
        cache.evict("all");
        String third = cache.get("all", () -> "reloaded");
        assertThat(third).isEqualTo("reloaded");
        assertThat(delegateGets.get()).isEqualTo(2);
    }
}
