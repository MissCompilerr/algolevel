package com.algolevel.analytics.service;

import com.algolevel.analytics.entity.AnalyticsEventEntity;
import com.algolevel.analytics.repository.AnalyticsEventRepository;
import com.algolevel.common.util.UuidV7Generator;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsEventService {

    private final AnalyticsEventRepository analyticsEventRepository;

    public AnalyticsEventService(AnalyticsEventRepository analyticsEventRepository) {
        this.analyticsEventRepository = analyticsEventRepository;
    }

    @Transactional
    public void recordEvent(
            UUID userId, UUID anonymousId, String eventName, String propertiesJson) {
        if (userId == null && anonymousId == null) {
            return;
        }
        analyticsEventRepository.save(
                new AnalyticsEventEntity(
                        UuidV7Generator.next(),
                        userId,
                        anonymousId,
                        eventName,
                        propertiesJson,
                        Instant.now()));
    }

    @Transactional
    public int attachGuestEventsToUser(UUID anonymousId, UUID userId) {
        if (anonymousId == null || userId == null) {
            return 0;
        }
        return analyticsEventRepository.attachAnonymousEventsToUser(anonymousId, userId);
    }
}
