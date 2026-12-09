package com.algolevel.study.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "study_responses")
public class StudyResponseEntity {

    @Id private UUID id;

    @Column(name = "session_id", nullable = false, unique = true)
    private UUID sessionId;

    @Column(name = "participant_id", nullable = false)
    private UUID participantId;

    @Column(name = "confidence_rating", nullable = false)
    private int confidenceRating;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StudyResponseEntity() {}

    public StudyResponseEntity(
            UUID id,
            UUID sessionId,
            UUID participantId,
            int confidenceRating,
            String feedback,
            Instant createdAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.participantId = participantId;
        this.confidenceRating = confidenceRating;
        this.feedback = feedback;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public int getConfidenceRating() {
        return confidenceRating;
    }
}
