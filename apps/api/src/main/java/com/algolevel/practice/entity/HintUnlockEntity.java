package com.algolevel.practice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hint_unlocks")
public class HintUnlockEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Column(name = "hint_level", nullable = false)
    private int hintLevel;

    @Column(name = "unlocked_at", nullable = false)
    private Instant unlockedAt;

    protected HintUnlockEntity() {}

    public HintUnlockEntity(
            UUID id,
            UUID userId,
            String anonymousId,
            UUID problemId,
            int hintLevel,
            Instant unlockedAt) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.problemId = problemId;
        this.hintLevel = hintLevel;
        this.unlockedAt = unlockedAt;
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

    public UUID getProblemId() {
        return problemId;
    }

    public int getHintLevel() {
        return hintLevel;
    }

    public Instant getUnlockedAt() {
        return unlockedAt;
    }
}
