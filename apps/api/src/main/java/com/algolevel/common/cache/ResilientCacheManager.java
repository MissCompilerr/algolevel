package com.algolevel.common.cache;

import com.algolevel.common.config.FeatureFlagProperties;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCache;
import org.springframework.cache.support.SimpleValueWrapper;

public class ResilientCacheManager implements CacheManager {

    private static final Logger log = LoggerFactory.getLogger(ResilientCacheManager.class);

    private final CacheManager delegate;
    private final FeatureFlagProperties featureFlags;
    private final int failureThreshold;
    private final Duration openDuration;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicReference<Instant> openUntil = new AtomicReference<>(null);
    private final AtomicLong totalHits = new AtomicLong(0);
    private final AtomicLong totalMisses = new AtomicLong(0);
    private final ConcurrentHashMap<
                    String, com.github.benmanes.caffeine.cache.Cache<Object, Object>>
            l1Caches = new ConcurrentHashMap<>();
    private static final Object NULL_SENTINEL = new Object();

    public ResilientCacheManager(
            CacheManager delegate,
            FeatureFlagProperties featureFlags,
            CacheProperties cacheProperties,
            MeterRegistry meterRegistry) {
        this(
                delegate,
                featureFlags,
                cacheProperties.getCircuitFailureThreshold(),
                Duration.ofSeconds(cacheProperties.getCircuitOpenSeconds()),
                Clock.systemUTC(),
                meterRegistry);
    }

    public ResilientCacheManager(
            CacheManager delegate,
            FeatureFlagProperties featureFlags,
            int failureThreshold,
            Duration openDuration,
            Clock clock,
            MeterRegistry meterRegistry) {
        this.delegate = delegate;
        this.featureFlags = featureFlags;
        this.failureThreshold = failureThreshold;
        this.openDuration = openDuration;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
        if (meterRegistry != null) {
            Gauge.builder(
                            "algolevel.cache.hit.ratio",
                            this,
                            mgr -> {
                                long h = mgr.totalHits.get();
                                long m = mgr.totalMisses.get();
                                long sum = h + m;
                                return sum == 0 ? 0.0 : (double) h / (double) sum;
                            })
                    .description("Cache hit ratio across public content caches")
                    .register(meterRegistry);
        }
    }

    public boolean isCircuitOpen() {
        Instant until = openUntil.get();
        if (until == null) {
            return false;
        }
        if (clock.instant().isBefore(until)) {
            return true;
        }
        openUntil.compareAndSet(until, null);
        return false;
    }

    @Override
    public Cache getCache(String name) {
        if (!featureFlags.isEnabled("cache.enabled") || isCircuitOpen()) {
            return new NoOpCache(name);
        }
        Cache underlying = delegate.getCache(name);
        if (underlying == null) {
            return new NoOpCache(name);
        }
        return new FailOpenCache(name, underlying, l1For(name));
    }

    private com.github.benmanes.caffeine.cache.Cache<Object, Object> l1For(String name) {
        return l1Caches.computeIfAbsent(
                name,
                ignored ->
                        Caffeine.newBuilder()
                                .expireAfterWrite(Duration.ofSeconds(60))
                                .maximumSize(500)
                                .build());
    }

    @Override
    public Collection<String> getCacheNames() {
        return delegate.getCacheNames();
    }

    private void recordHit(String cacheName) {
        totalHits.incrementAndGet();
        incrementCounter("algolevel.cache.hits", cacheName);
    }

    private void recordMiss(String cacheName) {
        totalMisses.incrementAndGet();
        incrementCounter("algolevel.cache.misses", cacheName);
    }

    private void recordEviction(String cacheName) {
        incrementCounter("algolevel.cache.evictions", cacheName);
    }

    private void recordError(String cacheName, RuntimeException ex) {
        incrementCounter("algolevel.cache.errors", cacheName);
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= failureThreshold) {
            openUntil.set(clock.instant().plus(openDuration));
            log.warn(
                    "Redis cache circuit breaker opened for {}s after {} errors (last on {}): {}",
                    openDuration.toSeconds(),
                    failures,
                    cacheName,
                    ex.getMessage());
        } else {
            log.warn("Redis cache fail-open on {}: {}", cacheName, ex.getMessage());
        }
    }

    private void recordSuccess() {
        consecutiveFailures.set(0);
        openUntil.set(null);
    }

    private void incrementCounter(String metricName, String cacheName) {
        if (meterRegistry != null) {
            Counter.builder(metricName).tag("cache", cacheName).register(meterRegistry).increment();
        }
    }

    private Timer.Sample startTimer() {
        return meterRegistry != null ? Timer.start(meterRegistry) : null;
    }

    private void stopTimer(Timer.Sample sample, String cacheName, String op) {
        if (sample != null && meterRegistry != null) {
            sample.stop(
                    Timer.builder("algolevel.cache.redis.latency")
                            .tag("cache", cacheName)
                            .tag("op", op)
                            .register(meterRegistry));
        }
    }

    private final class FailOpenCache implements Cache {
        private final String name;
        private final Cache target;
        private final com.github.benmanes.caffeine.cache.Cache<Object, Object> l1;
        private final ConcurrentHashMap<Object, Object> keyLocks = new ConcurrentHashMap<>();

        private FailOpenCache(
                String name,
                Cache target,
                com.github.benmanes.caffeine.cache.Cache<Object, Object> l1) {
            this.name = name;
            this.target = target;
            this.l1 = l1;
        }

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
            Object l1Val = l1.getIfPresent(key);
            if (l1Val != null) {
                recordHit(name);
                return new SimpleValueWrapper(l1Val == NULL_SENTINEL ? null : l1Val);
            }
            Timer.Sample sample = startTimer();
            try {
                ValueWrapper vw = target.get(key);
                recordSuccess();
                if (vw != null) {
                    Object unwrapped = vw.get();
                    l1.put(key, unwrapped != null ? unwrapped : NULL_SENTINEL);
                    recordHit(name);
                } else {
                    recordMiss(name);
                }
                return vw;
            } catch (RuntimeException ex) {
                recordError(name, ex);
                return null;
            } finally {
                stopTimer(sample, name, "get");
            }
        }

        @Override
        public <T> T get(Object key, Class<T> type) {
            Object l1Val = l1.getIfPresent(key);
            if (l1Val != null) {
                recordHit(name);
                if (l1Val == NULL_SENTINEL) {
                    return null;
                }
                return type != null ? type.cast(l1Val) : (T) l1Val;
            }
            Timer.Sample sample = startTimer();
            try {
                T val = target.get(key, type);
                recordSuccess();
                if (val != null) {
                    l1.put(key, val);
                    recordHit(name);
                } else {
                    recordMiss(name);
                }
                return val;
            } catch (RuntimeException ex) {
                recordError(name, ex);
                return null;
            } finally {
                stopTimer(sample, name, "get");
            }
        }

        @Override
        public <T> T get(Object key, Callable<T> valueLoader) {
            ValueWrapper existing = get(key);
            if (existing != null) {
                @SuppressWarnings("unchecked")
                T cached = (T) existing.get();
                return cached;
            }
            Object lock = keyLocks.computeIfAbsent(key, ignored -> new Object());
            synchronized (lock) {
                Object l1Val = l1.getIfPresent(key);
                if (l1Val != null) {
                    recordHit(name);
                    @SuppressWarnings("unchecked")
                    T cached = (T) (l1Val == NULL_SENTINEL ? null : l1Val);
                    return cached;
                }
                try {
                    T loaded = valueLoader.call();
                    put(key, loaded);
                    return loaded;
                } catch (Exception ex) {
                    if (ex instanceof RuntimeException re) {
                        throw re;
                    }
                    throw new ValueRetrievalException(key, valueLoader, ex);
                }
            }
        }

        @Override
        public void put(Object key, Object value) {
            l1.put(key, value != null ? value : NULL_SENTINEL);
            Timer.Sample sample = startTimer();
            try {
                target.put(key, value);
                recordSuccess();
            } catch (RuntimeException ex) {
                recordError(name, ex);
            } finally {
                stopTimer(sample, name, "put");
            }
        }

        @Override
        public void evict(Object key) {
            l1.invalidate(key);
            try {
                target.evict(key);
                recordEviction(name);
                recordSuccess();
            } catch (RuntimeException ex) {
                recordError(name, ex);
            }
        }

        @Override
        public void clear() {
            l1.invalidateAll();
            try {
                target.clear();
                recordEviction(name);
                recordSuccess();
            } catch (RuntimeException ex) {
                recordError(name, ex);
            }
        }
    }
}
