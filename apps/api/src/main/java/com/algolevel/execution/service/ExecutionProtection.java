package com.algolevel.execution.service;

import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionPort;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ExecutionProtection {

    private static final int DEFAULT_MAX_CONCURRENT = 4;
    private static final int DEFAULT_FAILURE_THRESHOLD = 3;
    private static final Duration DEFAULT_OPEN_DURATION = Duration.ofSeconds(30);

    private final ExecutionPort executionPort;
    private final Semaphore semaphore;
    private final int failureThreshold;
    private final Duration openDuration;
    private final Clock clock;

    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicReference<Instant> openUntil = new AtomicReference<>(null);

    @Autowired
    public ExecutionProtection(ExecutionPort executionPort) {
        this(
                executionPort,
                DEFAULT_MAX_CONCURRENT,
                DEFAULT_FAILURE_THRESHOLD,
                DEFAULT_OPEN_DURATION,
                Clock.systemUTC());
    }

    public ExecutionProtection(
            ExecutionPort executionPort,
            int maxConcurrent,
            int failureThreshold,
            Duration openDuration,
            Clock clock) {
        this.executionPort = executionPort;
        this.semaphore = new Semaphore(maxConcurrent);
        this.failureThreshold = failureThreshold;
        this.openDuration = openDuration;
        this.clock = clock;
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

    public ExecutionResult executeGuarded(
            ExecutionLanguage language, String source, String stdin, ExecutionLimits limits) {
        if (isCircuitOpen()) {
            return unavailable("Execution circuit breaker is open");
        }

        boolean acquired = false;
        try {
            acquired = semaphore.tryAcquire(2, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return unavailable("Execution interrupted while waiting for slot");
        }

        if (!acquired) {
            return unavailable("Execution queue is busy; please retry shortly");
        }

        try {
            ExecutionResult result = executionPort.execute(language, source, stdin, limits);
            if (result.status() == ExecutionStatus.UNAVAILABLE) {
                int failures = consecutiveFailures.incrementAndGet();
                if (failures >= failureThreshold) {
                    openUntil.set(clock.instant().plus(openDuration));
                }
            } else {
                consecutiveFailures.set(0);
                openUntil.set(null);
            }
            return result;
        } finally {
            semaphore.release();
        }
    }

    private static ExecutionResult unavailable(String reason) {
        return new ExecutionResult(ExecutionStatus.UNAVAILABLE, "", reason, "", -1, 0L);
    }
}
