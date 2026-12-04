package com.algolevel.quiz.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "missed_questions")
public class MissedQuestionEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(name = "algorithm_id", nullable = false)
    private UUID algorithmId;

    @Column(name = "miss_count", nullable = false)
    private int missCount;

    @Column(name = "last_missed_at", nullable = false)
    private Instant lastMissedAt;

    protected MissedQuestionEntity() {}

    public MissedQuestionEntity(
            UUID id, UUID userId, String anonymousId, UUID questionId, UUID algorithmId) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.questionId = questionId;
        this.algorithmId = algorithmId;
        this.missCount = 1;
        this.lastMissedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getAnonymousId() {
        return anonymousId;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public UUID getAlgorithmId() {
        return algorithmId;
    }

    public int getMissCount() {
        return missCount;
    }

    public void incrementMissCount() {
        this.missCount += 1;
        this.lastMissedAt = Instant.now();
    }
}
