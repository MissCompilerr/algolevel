package com.algolevel.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.algolevel.analytics.dto.TrackEventRequest;
import com.algolevel.analytics.entity.AnalyticsEventEntity;
import com.algolevel.analytics.repository.AnalyticsEventRepository;
import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.analytics.service.AnalyticsValidationService;
import com.algolevel.common.exception.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AnalyticsHardeningTest {

    private final AnalyticsValidationService validationService =
            new AnalyticsValidationService(new ObjectMapper());

    @Test
    void rejectsUnsupportedEventName() {
        TrackEventRequest req = new TrackEventRequest("hack_event", null, Map.of("a", 1));
        assertThatThrownBy(() -> validationService.validateClientEvent(req))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Unsupported analytics event");
    }

    @Test
    void rejectsPiiKeysEmailAndCodeSnippets() {
        TrackEventRequest emailKey =
                new TrackEventRequest("debug_run", null, Map.of("email", "user@example.com"));
        assertThatThrownBy(() -> validationService.validateClientEvent(emailKey))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Prohibited");

        TrackEventRequest emailValue =
                new TrackEventRequest("debug_run", null, Map.of("note", "contact me@test.edu"));
        assertThatThrownBy(() -> validationService.validateClientEvent(emailValue))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("email");

        TrackEventRequest codeKey =
                new TrackEventRequest("debug_run", null, Map.of("code", "def f(): pass"));
        assertThatThrownBy(() -> validationService.validateClientEvent(codeKey))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Prohibited");
    }

    @Test
    void rejectsOversizedPropertiesAndOversizedBatch() {
        String longVal = "x".repeat(250);
        Map<String, Object> bigMap = new java.util.HashMap<>();
        for (int i = 0; i < 20; i++) {
            bigMap.put("k" + i, longVal);
        }
        TrackEventRequest bigReq = new TrackEventRequest("viz_opened", null, bigMap);
        assertThatThrownBy(() -> validationService.validateClientEvent(bigReq))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("4096");

        List<TrackEventRequest> oversized = new ArrayList<>();
        for (int i = 0; i < 26; i++) {
            oversized.add(new TrackEventRequest("viz_opened", null, Map.of("algorithm", "bfs")));
        }
        assertThatThrownBy(() -> validationService.validateBatchSize(oversized))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("max size");
    }

    @Test
    void rejectsExcessiveFutureClockSkew() {
        TrackEventRequest future =
                new TrackEventRequest(
                        "viz_opened",
                        null,
                        Map.of("algorithm", "bfs"),
                        UUID.randomUUID().toString(),
                        UUID.randomUUID().toString(),
                        1,
                        Instant.now().plus(48, ChronoUnit.HOURS));
        assertThatThrownBy(() -> validationService.validateClientEvent(future))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("clock skew");
    }

    @Test
    void duplicateEventIdIsStoredOnlyOnce() {
        AnalyticsEventRepository repo = mock(AnalyticsEventRepository.class);
        UUID eventId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID anonId = UUID.randomUUID();

        when(repo.existsByEventId(eventId)).thenReturn(false, true);
        when(repo.saveAndFlush(any(AnalyticsEventEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AnalyticsEventService service = new AnalyticsEventService(repo);
        boolean first =
                service.recordValidatedEvent(
                        null, anonId, "viz_opened", "{}", eventId, sessionId, 1, Instant.now());
        boolean second =
                service.recordValidatedEvent(
                        null, anonId, "viz_opened", "{}", eventId, sessionId, 1, Instant.now());

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        verify(repo, times(1)).saveAndFlush(any());
    }
}
