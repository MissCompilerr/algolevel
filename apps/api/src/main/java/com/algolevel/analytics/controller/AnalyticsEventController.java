package com.algolevel.analytics.controller;

import com.algolevel.analytics.dto.TrackEventBatchRequest;
import com.algolevel.analytics.dto.TrackEventRequest;
import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.analytics.service.AnalyticsRateLimitService;
import com.algolevel.analytics.service.AnalyticsValidationService;
import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.security.ProgressActorResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Client and server learning event ingestion")
public class AnalyticsEventController {

    private final AnalyticsEventService analyticsEventService;
    private final AnalyticsValidationService validationService;
    private final AnalyticsRateLimitService rateLimitService;
    private final ProgressActorResolver actorResolver;

    public AnalyticsEventController(
            AnalyticsEventService analyticsEventService,
            AnalyticsValidationService validationService,
            AnalyticsRateLimitService rateLimitService,
            ProgressActorResolver actorResolver) {
        this.analyticsEventService = analyticsEventService;
        this.validationService = validationService;
        this.rateLimitService = rateLimitService;
        this.actorResolver = actorResolver;
    }

    @PostMapping("/events")
    @Operation(summary = "Record a client visualizer or learning analytics event")
    public ApiResponse<Void> recordClientEvent(
            @Valid @RequestBody TrackEventRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        AnalyticsValidationService.ValidatedEvent validated =
                validationService.validateClientEvent(body);
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        UUID anonUuid = parseUuidOrNull(actor.anonymousId(), body.anonymousId());
        rateLimitService.checkLimit(
                request.getRemoteAddr(),
                actor.userId() != null
                        ? "user:" + actor.userId()
                        : (anonUuid != null ? "anon:" + anonUuid : null));
        analyticsEventService.recordValidatedEvent(
                actor.userId(),
                anonUuid,
                validated.eventName(),
                validated.propertiesJson(),
                validated.eventId(),
                validated.sessionId(),
                validated.schemaVersion(),
                validated.clientOccurredAt());
        return ApiResponse.ok(null);
    }

    @PostMapping("/events/batch")
    @Operation(summary = "Record a batch of client learning analytics events")
    public ApiResponse<Map<String, Integer>> recordClientBatch(
            @Valid @RequestBody TrackEventBatchRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        validationService.validateBatchSize(body.events());
        List<AnalyticsValidationService.ValidatedEvent> validated =
                body.events().stream().map(validationService::validateClientEvent).toList();
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        String fallbackAnon = body.events().get(0).anonymousId();
        UUID anonUuid = parseUuidOrNull(actor.anonymousId(), fallbackAnon);
        rateLimitService.checkLimit(
                request.getRemoteAddr(),
                actor.userId() != null
                        ? "user:" + actor.userId()
                        : (anonUuid != null ? "anon:" + anonUuid : null));
        int inserted = analyticsEventService.recordBatch(actor.userId(), anonUuid, validated);
        return ApiResponse.ok(Map.of("accepted", inserted));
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
