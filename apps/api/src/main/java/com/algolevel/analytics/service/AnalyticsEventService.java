package com.algolevel.analytics.service;

import com.algolevel.analytics.entity.AnalyticsEventEntity;
import com.algolevel.analytics.repository.AnalyticsEventRepository;
import com.algolevel.common.util.UuidV7Generator;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsEventService {

    private static final Duration RETENTION_PERIOD = Duration.ofDays(180);

    private final AnalyticsEventRepository analyticsEventRepository;

    public AnalyticsEventService(AnalyticsEventRepository analyticsEventRepository) {
        this.analyticsEventRepository = analyticsEventRepository;
    }

    @Transactional
    public void recordEvent(
            UUID userId, UUID anonymousId, String eventName, String propertiesJson) {
        recordValidatedEvent(userId, anonymousId, eventName, propertiesJson, null, null, 1, null);
    }

    @Transactional
    public boolean recordValidatedEvent(
            UUID userId,
            UUID anonymousId,
            String eventName,
            String propertiesJson,
            UUID eventId,
            UUID sessionId,
            int schemaVersion,
            Instant clientOccurredAt) {
        if (userId == null && anonymousId == null) {
            return false;
        }
        if (eventId != null && analyticsEventRepository.existsByEventId(eventId)) {
            return false;
        }
        try {
            analyticsEventRepository.saveAndFlush(
                    new AnalyticsEventEntity(
                            UuidV7Generator.next(),
                            userId,
                            anonymousId,
                            eventName,
                            propertiesJson,
                            Instant.now(),
                            eventId,
                            sessionId,
                            schemaVersion,
                            clientOccurredAt));
            return true;
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate eventId insert: treat as idempotent
            if (eventId != null) {
                return false;
            }
            throw ex;
        }
    }

    @Transactional
    public int recordBatch(
            UUID userId, UUID anonymousId, List<AnalyticsValidationService.ValidatedEvent> events) {
        int inserted = 0;
        for (AnalyticsValidationService.ValidatedEvent ev : events) {
            if (recordValidatedEvent(
                    userId,
                    anonymousId,
                    ev.eventName(),
                    ev.propertiesJson(),
                    ev.eventId(),
                    ev.sessionId(),
                    ev.schemaVersion(),
                    ev.clientOccurredAt())) {
                inserted++;
            }
        }
        return inserted;
    }

    @Transactional
    public int attachGuestEventsToUser(UUID anonymousId, UUID userId) {
        if (anonymousId == null || userId == null) {
            return 0;
        }
        return analyticsEventRepository.attachAnonymousEventsToUser(anonymousId, userId);
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public int purgeExpiredEvents() {
        return analyticsEventRepository.deleteExpiredBefore(Instant.now().minus(RETENTION_PERIOD));
    }
}
