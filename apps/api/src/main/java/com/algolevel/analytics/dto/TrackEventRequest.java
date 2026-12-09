package com.algolevel.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.Map;

public record TrackEventRequest(
        @NotBlank String eventName,
        String anonymousId,
        Map<String, Object> properties,
        String eventId,
        String sessionId,
        Integer schemaVersion,
        Instant clientOccurredAt) {

    public TrackEventRequest(String eventName, String anonymousId, Map<String, Object> properties) {
        this(eventName, anonymousId, properties, null, null, 1, null);
    }
}
