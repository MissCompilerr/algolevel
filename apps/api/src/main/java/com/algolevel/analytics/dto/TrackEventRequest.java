package com.algolevel.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.Map;

public record TrackEventRequest(
        @NotBlank String eventName, String anonymousId, Map<String, Object> properties) {}
