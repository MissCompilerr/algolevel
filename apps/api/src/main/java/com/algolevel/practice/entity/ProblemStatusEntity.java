package com.algolevel.practice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "problem_status")
public class ProblemStatusEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "problem_id", nullable = false)
    private UUID problemId;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "solved_at")
    private Instant solvedAt;

    @Column(name = "verification_level", length = 24)
    private String verificationLevel;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProblemStatusEntity() {}

    public ProblemStatusEntity(
            UUID id,
            UUID userId,
            String anonymousId,
            UUID problemId,
            String status,
            int attempts,
            int failedAttempts,
            Instant solvedAt,
            String verificationLevel,
            Instant updatedAt) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.problemId = problemId;
        this.status = status;
        this.attempts = attempts;
        this.failedAttempts = failedAttempts;
        this.solvedAt = solvedAt;
        this.verificationLevel = verificationLevel;
        this.updatedAt = updatedAt;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public void setFailedAttempts(int failedAttempts) {
        this.failedAttempts = failedAttempts;
    }

    public Instant getSolvedAt() {
        return solvedAt;
    }

    public void setSolvedAt(Instant solvedAt) {
        this.solvedAt = solvedAt;
    }

    public String getVerificationLevel() {
        return verificationLevel;
    }

    public void setVerificationLevel(String verificationLevel) {
        this.verificationLevel = verificationLevel;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
