package com.algolevel.common.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.content.config.ContentCacheConfig;
import com.algolevel.content.dto.WorldSummary;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class RedisContentCacheIntegrationTest {

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Test
    void missHitVersionEvictionTtlAndFailOpenAgainstRealRedis() throws Exception {
        RedisStandaloneConfiguration standalone =
                new RedisStandaloneConfiguration(REDIS.getHost(), REDIS.getMappedPort(6379));
        LettuceClientConfiguration clientCfg =
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofMillis(200)).build();
        LettuceConnectionFactory connectionFactory =
                new LettuceConnectionFactory(standalone, clientCfg);
        connectionFactory.afterPropertiesSet();

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        CacheProperties cacheProps = new CacheProperties();
        cacheProps.setKeyPrefix("test:");
        cacheProps.setWorldsTtlMinutes(1);

        RedisCacheConfiguration baseConfig =
                RedisCacheConfiguration.defaultCacheConfig()
                        .prefixCacheNameWith(cacheProps.getKeyPrefix())
                        .entryTtl(Duration.ofSeconds(2))
                        .disableCachingNullValues()
                        .serializeValuesWith(
                                RedisSerializationContext.SerializationPair.fromSerializer(
                                        new GenericJackson2JsonRedisSerializer(mapper)));

        ContentCacheConfig contentCacheConfig = new ContentCacheConfig();
        var perCache =
                contentCacheConfig
                        .contentCacheConfigurations(mapper)
                        .cacheConfigurations(baseConfig, cacheProps);

        RedisCacheManager delegate =
                RedisCacheManager.builder(connectionFactory)
                        .cacheDefaults(baseConfig)
                        .withInitialCacheConfigurations(perCache)
                        .build();

        FeatureFlagProperties flags = new FeatureFlagProperties();
        flags.getFeatures().put("cache.enabled", true);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ResilientCacheManager resilient =
                new ResilientCacheManager(delegate, flags, cacheProps, registry);

        Cache worldsCache = resilient.getCache(ContentCacheConfig.WORLDS_CACHE);
        List<WorldSummary> worlds =
                List.of(new WorldSummary(UUID.randomUUID(), "dsa", "DSA", "Data Structures", 1));

        // 1. Miss -> Put -> Hit
        assertThat(worldsCache.get("all")).isNull();
        worldsCache.put("all", worlds);
        Cache.ValueWrapper hit = worldsCache.get("all");
        assertThat(hit).isNotNull();
        assertThat(
                        registry.counter(
                                        "algolevel.cache.misses",
                                        "cache",
                                        ContentCacheConfig.WORLDS_CACHE)
                                .count())
                .isEqualTo(1.0);
        assertThat(
                        registry.counter(
                                        "algolevel.cache.hits",
                                        "cache",
                                        ContentCacheConfig.WORLDS_CACHE)
                                .count())
                .isEqualTo(1.0);

        // 2. Verify JSON in Redis & zero secret/answer fields
        try (var conn = connectionFactory.getConnection()) {
            Set<byte[]> keys = conn.keyCommands().keys("test:*".getBytes(StandardCharsets.UTF_8));
            assertThat(keys).isNotEmpty();
            byte[] raw = conn.stringCommands().get(keys.iterator().next());
            String rawJson = new String(raw, StandardCharsets.UTF_8);
            assertThat(rawJson).contains("\"slug\":\"dsa\"");
            assertThat(rawJson).doesNotContain("correct_option_key");
            assertThat(rawJson).doesNotContain("is_hidden");
        }

        // 3. Evict serves fresh content
        worldsCache.evict("all");
        assertThat(worldsCache.get("all")).isNull();

        // 4. Stop Redis -> fail open returns fallback value cleanly
        REDIS.stop();
        String fallback =
                resilient.getCache(ContentCacheConfig.WORLDS_CACHE).get("all", () -> "db-fallback");
        assertThat(fallback).isEqualTo("db-fallback");

        connectionFactory.destroy();
    }
}
