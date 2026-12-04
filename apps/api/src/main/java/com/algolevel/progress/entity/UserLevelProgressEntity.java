package com.algolevel.progress.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_level_progress")
public class UserLevelProgressEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "level_id", nullable = false)
    private UUID levelId;

    @Column(name = "algorithm_version_id")
    private UUID algorithmVersionId;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(nullable = false)
    private int stars;

    @Column(name = "best_score", nullable = false)
    private int bestScore;

    @Column(name = "concept_done", nullable = false)
    private boolean conceptDone;

    @Column(name = "visualize_done", nullable = false)
    private boolean visualizeDone;

    @Column(name = "code_done", nullable = false)
    private boolean codeDone;

    @Column(name = "practice_done", nullable = false)
    private boolean practiceDone;

    @Column(name = "quiz_done", nullable = false)
    private boolean quizDone;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserLevelProgressEntity() {}

    public UserLevelProgressEntity(
            UUID id,
            UUID userId,
            String anonymousId,
            UUID levelId,
            UUID algorithmVersionId,
            String status) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.levelId = levelId;
        this.algorithmVersionId = algorithmVersionId;
        this.status = status;
        this.stars = 0;
        this.bestScore = 0;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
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

    public String getAnonymousId() {
        return anonymousId;
    }

    public void setAnonymousId(String anonymousId) {
        this.anonymousId = anonymousId;
    }

    public UUID getLevelId() {
        return levelId;
    }

    public UUID getAlgorithmVersionId() {
        return algorithmVersionId;
    }

    public void setAlgorithmVersionId(UUID algorithmVersionId) {
        this.algorithmVersionId = algorithmVersionId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getStars() {
        return stars;
    }

    public void setStars(int stars) {
        this.stars = stars;
    }

    public int getBestScore() {
        return bestScore;
    }

    public void setBestScore(int bestScore) {
        this.bestScore = bestScore;
    }

    public boolean isConceptDone() {
        return conceptDone;
    }

    public void setConceptDone(boolean conceptDone) {
        this.conceptDone = conceptDone;
    }

    public boolean isVisualizeDone() {
        return visualizeDone;
    }

    public void setVisualizeDone(boolean visualizeDone) {
        this.visualizeDone = visualizeDone;
    }

    public boolean isCodeDone() {
        return codeDone;
    }

    public void setCodeDone(boolean codeDone) {
        this.codeDone = codeDone;
    }

    public boolean isPracticeDone() {
        return practiceDone;
    }

    public void setPracticeDone(boolean practiceDone) {
        this.practiceDone = practiceDone;
    }

    public boolean isQuizDone() {
        return quizDone;
    }

    public void setQuizDone(boolean quizDone) {
        this.quizDone = quizDone;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
