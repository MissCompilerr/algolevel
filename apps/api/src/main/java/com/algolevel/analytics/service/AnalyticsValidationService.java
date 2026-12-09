package com.algolevel.analytics.service;

import com.algolevel.analytics.dto.TrackEventRequest;
import com.algolevel.common.exception.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsValidationService {

    public static final int MAX_BATCH_SIZE = 25;
    public static final int MAX_PROPERTIES_BYTES = 4096;
    private static final int MAX_STRING_PROPERTY_LENGTH = 256;
    private static final Duration MAX_FUTURE_SKEW = Duration.ofHours(24);

    public static final Set<String> ALLOWED_CLIENT_EVENTS =
            Set.of(
                    "viz_opened",
                    "viz_played",
                    "viz_completed",
                    "input_customized",
                    "step_scrubbed",
                    "debug_run",
                    "debug_error",
                    "divergence_shown");

    public static final Set<String> ALLOWED_ALL_EVENTS =
            Set.of(
                    "viz_opened",
                    "viz_played",
                    "viz_completed",
                    "input_customized",
                    "step_scrubbed",
                    "debug_run",
                    "debug_error",
                    "divergence_shown",
                    "guest_session_created",
                    "quiz_started",
                    "quiz_submitted",
                    "quiz_passed",
                    "level_completed",
                    "problem_opened",
                    "problem_run",
                    "problem_submitted",
                    "problem_solved",
                    "hint_unlocked",
                    "study_started",
                    "study_learning_ended",
                    "study_quiz_passed",
                    "study_abandoned");

    private static final Set<String> PROHIBITED_KEYS =
            Set.of(
                    "email",
                    "name",
                    "fullname",
                    "username",
                    "code",
                    "sourcecode",
                    "source",
                    "comment",
                    "feedback",
                    "password",
                    "token",
                    "secret");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private final ObjectMapper objectMapper;

    public AnalyticsValidationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void validateBatchSize(List<TrackEventRequest> events) {
        if (events == null || events.isEmpty()) {
            throw new DomainException(
                    "Analytics batch must not be empty",
                    HttpStatus.BAD_REQUEST,
                    "EMPTY_ANALYTICS_BATCH");
        }
        if (events.size() > MAX_BATCH_SIZE) {
            throw new DomainException(
                    "Analytics batch exceeds max size of " + MAX_BATCH_SIZE,
                    HttpStatus.BAD_REQUEST,
                    "ANALYTICS_BATCH_TOO_LARGE");
        }
    }

    public ValidatedEvent validateClientEvent(TrackEventRequest request) {
        if (!ALLOWED_CLIENT_EVENTS.contains(request.eventName())) {
            throw new DomainException(
                    "Unsupported analytics event: " + request.eventName(),
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ANALYTICS_EVENT");
        }
        int schemaVersion = request.schemaVersion() != null ? request.schemaVersion() : 1;
        if (schemaVersion < 1 || schemaVersion > 1) {
            throw new DomainException(
                    "Unsupported schemaVersion: " + schemaVersion,
                    HttpStatus.BAD_REQUEST,
                    "INVALID_SCHEMA_VERSION");
        }
        Instant clientOccurredAt = validateClientTimestamp(request.clientOccurredAt());
        String propsJson = validateAndSerializeProperties(request.properties());
        UUID eventId = parseUuidOrNull(request.eventId(), "eventId");
        UUID sessionId = parseUuidOrNull(request.sessionId(), "sessionId");
        return new ValidatedEvent(
                request.eventName(),
                propsJson,
                eventId,
                sessionId,
                schemaVersion,
                clientOccurredAt);
    }

    public String validateAndSerializeProperties(Map<String, Object> properties) {
        if (properties == null || properties.isEmpty()) {
            return "{}";
        }
        validateMapRecursive(properties);
        try {
            String json = objectMapper.writeValueAsString(properties);
            if (json.getBytes(StandardCharsets.UTF_8).length > MAX_PROPERTIES_BYTES) {
                throw new DomainException(
                        "Analytics event properties exceed " + MAX_PROPERTIES_BYTES + " bytes",
                        HttpStatus.BAD_REQUEST,
                        "ANALYTICS_EVENT_TOO_LARGE");
            }
            return json;
        } catch (DomainException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DomainException(
                    "Invalid analytics properties payload",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ANALYTICS_PROPERTIES");
        }
    }

    private void validateMapRecursive(Map<?, ?> map) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT);
            if (PROHIBITED_KEYS.contains(key)) {
                throw new DomainException(
                        "Prohibited analytics property key: " + entry.getKey(),
                        HttpStatus.BAD_REQUEST,
                        "PROHIBITED_ANALYTICS_PROPERTY");
            }
            validateValue(entry.getValue());
        }
    }

    private void validateValue(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean) {
            return;
        }
        if (value instanceof String str) {
            if (str.length() > MAX_STRING_PROPERTY_LENGTH) {
                throw new DomainException(
                        "Analytics string property exceeds max length ("
                                + MAX_STRING_PROPERTY_LENGTH
                                + ")",
                        HttpStatus.BAD_REQUEST,
                        "PROHIBITED_ANALYTICS_PROPERTY");
            }
            if (EMAIL_PATTERN.matcher(str).find()) {
                throw new DomainException(
                        "Analytics properties must not contain email addresses",
                        HttpStatus.BAD_REQUEST,
                        "PROHIBITED_ANALYTICS_PROPERTY");
            }
            return;
        }
        if (value instanceof Map<?, ?> nested) {
            validateMapRecursive(nested);
            return;
        }
        if (value instanceof Iterable<?> list) {
            for (Object item : list) {
                validateValue(item);
            }
            return;
        }
        throw new DomainException(
                "Unsupported analytics property value type",
                HttpStatus.BAD_REQUEST,
                "INVALID_ANALYTICS_PROPERTIES");
    }

    private Instant validateClientTimestamp(Instant clientOccurredAt) {
        if (clientOccurredAt == null) {
            return null;
        }
        if (clientOccurredAt.isAfter(Instant.now().plus(MAX_FUTURE_SKEW))) {
            throw new DomainException(
                    "clientOccurredAt clock skew exceeds 24 hours",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CLOCK_SKEW");
        }
        return clientOccurredAt;
    }

    private UUID parseUuidOrNull(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new DomainException(
                    "Invalid UUID for " + fieldName,
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ANALYTICS_UUID");
        }
    }

    public record ValidatedEvent(
            String eventName,
            String propertiesJson,
            UUID eventId,
            UUID sessionId,
            int schemaVersion,
            Instant clientOccurredAt) {}
}
