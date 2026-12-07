package com.algolevel.common.cache;

import com.algolevel.common.config.FeatureFlagProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

@Configuration
@EnableCaching
@EnableConfigurationProperties(CacheProperties.class)
public class ResilientRedisCacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(ResilientRedisCacheConfig.class);

    public interface CacheConfigurationContributor {
        Map<String, RedisCacheConfiguration> cacheConfigurations(
                RedisCacheConfiguration baseConfig, CacheProperties props);
    }

    @Bean
    public CacheManager cacheManager(
            ObjectProvider<RedisConnectionFactory> connectionFactoryProvider,
            FeatureFlagProperties featureFlags,
            CacheProperties cacheProperties,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            List<CacheConfigurationContributor> contributors) {
        RedisConnectionFactory connectionFactory = connectionFactoryProvider.getIfAvailable();
        MeterRegistry meterRegistry = meterRegistryProvider.getIfAvailable();

        if (connectionFactory == null) {
            return new ResilientCacheManager(
                    new NoOpCacheManager(), featureFlags, cacheProperties, meterRegistry);
        }

        RedisCacheConfiguration baseConfig =
                RedisCacheConfiguration.defaultCacheConfig()
                        .prefixCacheNameWith(cacheProperties.getKeyPrefix())
                        .entryTtl(Duration.ofMinutes(cacheProperties.getAlgorithmTtlMinutes()))
                        .disableCachingNullValues()
                        .serializeValuesWith(
                                RedisSerializationContext.SerializationPair.fromSerializer(
                                        new GenericJackson2JsonRedisSerializer()));

        Map<String, RedisCacheConfiguration> perCache = new HashMap<>();
        for (CacheConfigurationContributor contributor : contributors) {
            perCache.putAll(contributor.cacheConfigurations(baseConfig, cacheProperties));
        }

        RedisCacheManager redisCacheManager =
                RedisCacheManager.builder(connectionFactory)
                        .cacheDefaults(baseConfig)
                        .withInitialCacheConfigurations(perCache)
                        .build();

        return new ResilientCacheManager(
                redisCacheManager, featureFlags, cacheProperties, meterRegistry);
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
                log.warn(
                        "Fail-open cache GET error ({}:{}): {}",
                        cache.getName(),
                        key,
                        ex.getMessage());
            }

            @Override
            public void handleCachePutError(
                    RuntimeException ex, Cache cache, Object key, Object value) {
                log.warn(
                        "Fail-open cache PUT error ({}:{}): {}",
                        cache.getName(),
                        key,
                        ex.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException ex, Cache cache, Object key) {
                log.warn(
                        "Fail-open cache EVICT error ({}:{}): {}",
                        cache.getName(),
                        key,
                        ex.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException ex, Cache cache) {
                log.warn("Fail-open cache CLEAR error ({}): {}", cache.getName(), ex.getMessage());
            }
        };
    }
}
