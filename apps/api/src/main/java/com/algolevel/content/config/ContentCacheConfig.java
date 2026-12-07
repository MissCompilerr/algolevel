package com.algolevel.content.config;

import com.algolevel.common.cache.ResilientRedisCacheConfig.CacheConfigurationContributor;
import com.algolevel.content.dto.AlgorithmDetailResponse;
import com.algolevel.content.dto.LevelSummary;
import com.algolevel.content.dto.PracticeProblemPublicSummary;
import com.algolevel.content.dto.WorldSummary;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

@Configuration
public class ContentCacheConfig {

    public static final String WORLDS_CACHE = "content:worlds";
    public static final String LEVELS_CACHE = "content:levels";
    public static final String ALGORITHM_CACHE = "content:algorithm";
    public static final String PRACTICE_PUBLIC_CACHE = "content:practice";

    @Bean
    public CacheConfigurationContributor contentCacheConfigurations(ObjectMapper objectMapper) {
        return (baseConfig, props) ->
                Map.of(
                        WORLDS_CACHE,
                        typedConfig(
                                baseConfig,
                                objectMapper,
                                objectMapper
                                        .getTypeFactory()
                                        .constructCollectionType(List.class, WorldSummary.class),
                                props.getWorldsTtlMinutes()),
                        LEVELS_CACHE,
                        typedConfig(
                                baseConfig,
                                objectMapper,
                                objectMapper
                                        .getTypeFactory()
                                        .constructCollectionType(List.class, LevelSummary.class),
                                props.getLevelsTtlMinutes()),
                        ALGORITHM_CACHE,
                        typedConfig(
                                baseConfig,
                                objectMapper,
                                objectMapper.constructType(AlgorithmDetailResponse.class),
                                props.getAlgorithmTtlMinutes()),
                        PRACTICE_PUBLIC_CACHE,
                        typedConfig(
                                baseConfig,
                                objectMapper,
                                objectMapper
                                        .getTypeFactory()
                                        .constructCollectionType(
                                                List.class, PracticeProblemPublicSummary.class),
                                props.getPracticeTtlMinutes()));
    }

    private static RedisCacheConfiguration typedConfig(
            RedisCacheConfiguration baseConfig,
            ObjectMapper objectMapper,
            JavaType javaType,
            long ttlMinutes) {
        Jackson2JsonRedisSerializer<Object> serializer =
                new Jackson2JsonRedisSerializer<>(objectMapper, javaType);
        return baseConfig
                .entryTtl(Duration.ofMinutes(ttlMinutes))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(serializer));
    }
}
