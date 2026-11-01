package com.algolevel.common.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SentryConfig {

    private static final Logger log = LoggerFactory.getLogger(SentryConfig.class);

    @Value("${sentry.dsn:}")
    private String sentryDsn;

    @PostConstruct
    public void init() {
        if (sentryDsn == null || sentryDsn.isBlank()) {
            log.info("Sentry error tracking is disabled (SENTRY_DSN is not configured).");
        } else {
            log.info("Sentry error tracking initialized with configured DSN.");
        }
    }
}

