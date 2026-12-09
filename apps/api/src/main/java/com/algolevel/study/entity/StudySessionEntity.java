package com.algolevel.study.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "study_sessions")
public class StudySessionEntity {

    @Id private UUID id;

    @Column(name = "participant_id", nullable = false)
    private UUID participantId;

    @Column(name = "algorithm_slug", nullable = false, length = 64)
    private String algorithmSlug;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "learning_ended_at")
    private Instant learningEndedAt;

    @Column(name = "passed_at")
    private Instant passedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "attempts_count", nullable = false)
    private int attemptsCount;

    @Column(name = "first_attempt_score")
    private Integer firstAttemptScore;

    @Column(name = "passing_score")
    private Integer passingScore;

    @Column(name = "time_to_pass_seconds")
    private Long timeToPassSeconds;

    @Column(name = "last_active_at", nullable = false)
    private Instant lastActiveAt;

    protected StudySessionEntity() {}

    public StudySessionEntity(
            UUID id, UUID participantId, String algorithmSlug, String status, Instant startedAt) {
        this.id = id;
        this.participantId = participantId;
        this.algorithmSlug = algorithmSlug;
        this.status = status;
        this.startedAt = startedAt;
        this.lastActiveAt = startedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getParticipantId() {
        return participantId;
    }

    public String getAlgorithmSlug() {
        return algorithmSlug;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getLearningEndedAt() {
        return learningEndedAt;
    }

    public void setLearningEndedAt(Instant learningEndedAt) {
        this.learningEndedAt = learningEndedAt;
    }

    public Instant getPassedAt() {
        return passedAt;
    }

    public void setPassedAt(Instant passedAt) {
        this.passedAt = passedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Instant endedAt) {
        this.endedAt = endedAt;
    }

    public int getAttemptsCount() {
        return attemptsCount;
    }

    public void setAttemptsCount(int attemptsCount) {
        this.attemptsCount = attemptsCount;
    }

    public Integer getFirstAttemptScore() {
        return firstAttemptScore;
    }

    public void setFirstAttemptScore(Integer firstAttemptScore) {
        this.firstAttemptScore = firstAttemptScore;
    }

    public Integer getPassingScore() {
        return passingScore;
    }

    public void setPassingScore(Integer passingScore) {
        this.passingScore = passingScore;
    }

    public Long getTimeToPassSeconds() {
        return timeToPassSeconds;
    }

    public void setTimeToPassSeconds(Long timeToPassSeconds) {
        this.timeToPassSeconds = timeToPassSeconds;
    }

    public Instant getLastActiveAt() {
        return lastActiveAt;
    }

    public void setLastActiveAt(Instant lastActiveAt) {
        this.lastActiveAt = lastActiveAt;
    }
}
