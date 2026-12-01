package com.algolevel.auth.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class AuthMetrics {

    private final Counter registrations;
    private final Counter loginSuccess;
    private final Counter loginFailure;
    private final Counter refreshReuse;

    public AuthMetrics(MeterRegistry registry) {
        this.registrations =
                Counter.builder("algolevel.auth.registrations")
                        .description("Total user registrations")
                        .register(registry);
        this.loginSuccess =
                Counter.builder("algolevel.auth.logins.success")
                        .description("Successful user logins")
                        .register(registry);
        this.loginFailure =
                Counter.builder("algolevel.auth.logins.failure")
                        .description("Failed user logins")
                        .register(registry);
        this.refreshReuse =
                Counter.builder("algolevel.auth.refresh.reuse")
                        .description("Detected refresh token reuse incidents")
                        .register(registry);
    }

    public void incrementRegistration() {
        registrations.increment();
    }

    public void incrementLoginSuccess() {
        loginSuccess.increment();
    }

    public void incrementLoginFailure() {
        loginFailure.increment();
    }

    public void incrementRefreshReuse() {
        refreshReuse.increment();
    }
}
