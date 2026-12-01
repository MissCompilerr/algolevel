package com.algolevel.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "analytics_events")
public class AnalyticsEventEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id")
    private UUID anonymousId;

    @Column(name = "event_name", nullable = false, length = 64)
    private String eventName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String properties = "{}";

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AnalyticsEventEntity() {}

    public AnalyticsEventEntity(
            UUID id,
            UUID userId,
            UUID anonymousId,
            String eventName,
            String properties,
            Instant occurredAt) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.eventName = eventName;
        this.properties = properties != null ? properties : "{}";
        this.occurredAt = occurredAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public UUID getAnonymousId() {
        return anonymousId;
    }

    public String getEventName() {
        return eventName;
    }

    public String getProperties() {
        return properties;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
