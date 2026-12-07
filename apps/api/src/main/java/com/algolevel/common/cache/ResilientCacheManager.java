package com.algolevel.common.cache;

import com.algolevel.common.config.FeatureFlagProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCache;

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
        return new FailOpenCache(name, underlying);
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

        private FailOpenCache(String name, Cache target) {
            this.name = name;
            this.target = target;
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
            Timer.Sample sample = startTimer();
            try {
                ValueWrapper vw = target.get(key);
                recordSuccess();
                if (vw != null) {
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
            Timer.Sample sample = startTimer();
            try {
                T val = target.get(key, type);
                recordSuccess();
                if (val != null) {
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
        public synchronized <T> T get(Object key, Callable<T> valueLoader) {
            ValueWrapper existing = get(key);
            if (existing != null) {
                @SuppressWarnings("unchecked")
                T cached = (T) existing.get();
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

        @Override
        public void put(Object key, Object value) {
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
