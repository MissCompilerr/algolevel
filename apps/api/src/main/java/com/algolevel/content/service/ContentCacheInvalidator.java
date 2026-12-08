package com.algolevel.content.service;

import com.algolevel.content.config.ContentCacheConfig;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

@Service
public class ContentCacheInvalidator {

    private static final Logger log = LoggerFactory.getLogger(ContentCacheInvalidator.class);
    private static final Logger auditLog = LoggerFactory.getLogger("ADMIN_AUDIT");

    private static final List<String> CONTENT_CACHES =
            List.of(
                    ContentCacheConfig.WORLDS_CACHE,
                    ContentCacheConfig.LEVELS_CACHE,
                    ContentCacheConfig.ALGORITHM_CACHE,
                    ContentCacheConfig.PRACTICE_PUBLIC_CACHE);

    private final CacheManager cacheManager;

    public ContentCacheInvalidator(ObjectProvider<CacheManager> cacheManagerProvider) {
        this.cacheManager =
                cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
    }

    public void evictAfterSync(List<String> changedSlugs) {
        if (cacheManager == null || changedSlugs == null || changedSlugs.isEmpty()) {
            return;
        }
        clearCache(ContentCacheConfig.WORLDS_CACHE);
        clearCache(ContentCacheConfig.LEVELS_CACHE);
        clearCache(ContentCacheConfig.ALGORITHM_CACHE);
        clearCache(ContentCacheConfig.PRACTICE_PUBLIC_CACHE);
        log.info("Evicted content caches after version change for slugs={}", changedSlugs);
    }

    public int flushAll(String actor) {
        int cleared = 0;
        if (cacheManager != null) {
            for (String cacheName : CONTENT_CACHES) {
                if (clearCache(cacheName)) {
                    cleared++;
                }
            }
        }
        auditLog.info(
                "event=CONTENT_CACHE_FLUSH actor={} cachesCleared={} requestId={}",
                actor,
                cleared,
                MDC.get("X-Request-Id"));
        return cleared;
    }

    private boolean clearCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return false;
        }
        cache.clear();
        return true;
    }
}
