package com.algolevel.practice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "submissions")
public class SubmissionEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Column(nullable = false, length = 16)
    private String language;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String code;

    @Column(nullable = false, length = 24)
    private String verdict;

    @Column(name = "verification_level", nullable = false, length = 24)
    private String verificationLevel;

    @Column(name = "counts_for_xp", nullable = false)
    private boolean countsForXp;

    @Column(name = "runtime_ms")
    private Integer runtimeMs;

    @Column(name = "passed_count", nullable = false)
    private int passedCount;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SubmissionEntity() {}

    public SubmissionEntity(
            UUID id,
            UUID userId,
            String anonymousId,
            UUID problemId,
            String language,
            String code,
            String verdict,
            String verificationLevel,
            boolean countsForXp,
            Integer runtimeMs,
            int passedCount,
            int totalCount,
            String idempotencyKey,
            Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.problemId = problemId;
        this.language = language;
        this.code = code;
        this.verdict = verdict;
        this.verificationLevel = verificationLevel;
        this.countsForXp = countsForXp;
        this.runtimeMs = runtimeMs;
        this.passedCount = passedCount;
        this.totalCount = totalCount;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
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

    public String getLanguage() {
        return language;
    }

    public String getCode() {
        return code;
    }

    public String getVerdict() {
        return verdict;
    }

    public String getVerificationLevel() {
        return verificationLevel;
    }

    public boolean isCountsForXp() {
        return countsForXp;
    }

    public Integer getRuntimeMs() {
        return runtimeMs;
    }

    public int getPassedCount() {
        return passedCount;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
