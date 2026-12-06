package com.algolevel.analytics.controller;

import com.algolevel.analytics.dto.TrackEventRequest;
import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.security.ProgressActorResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Client and server learning event ingestion")
public class AnalyticsEventController {

    private static final Set<String> ALLOWED_CLIENT_EVENTS =
            Set.of(
                    "viz_opened",
                    "viz_played",
                    "viz_completed",
                    "input_customized",
                    "step_scrubbed",
                    "debug_run",
                    "debug_error",
                    "divergence_shown");

    private final AnalyticsEventService analyticsEventService;
    private final ProgressActorResolver actorResolver;
    private final ObjectMapper objectMapper;

    public AnalyticsEventController(
            AnalyticsEventService analyticsEventService,
            ProgressActorResolver actorResolver,
            ObjectMapper objectMapper) {
        this.analyticsEventService = analyticsEventService;
        this.actorResolver = actorResolver;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/events")
    @Operation(summary = "Record a client visualizer or learning analytics event")
    public ApiResponse<Void> recordClientEvent(
            @Valid @RequestBody TrackEventRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        if (!ALLOWED_CLIENT_EVENTS.contains(body.eventName())) {
            throw new DomainException(
                    "Unsupported analytics event: " + body.eventName(),
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ANALYTICS_EVENT");
        }
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        UUID anonUuid = parseUuidOrNull(actor.anonymousId(), body.anonymousId());
        String propsJson = "{}";
        if (body.properties() != null && !body.properties().isEmpty()) {
            try {
                propsJson = objectMapper.writeValueAsString(body.properties());
            } catch (Exception ignored) {
                propsJson = "{}";
            }
        }
        analyticsEventService.recordEvent(actor.userId(), anonUuid, body.eventName(), propsJson);
        return ApiResponse.ok(null);
    }

    private UUID parseUuidOrNull(String primary, String fallback) {
        for (String candidate : new String[] {primary, fallback}) {
            if (candidate != null && !candidate.isBlank()) {
                try {
                    return UUID.fromString(candidate.trim());
                } catch (IllegalArgumentException ignored) {
                    // ignore non-UUID values
                }
            }
        }
        return null;
    }
}
