package com.algolevel.study.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "study_participants")
public class StudyParticipantEntity {

    @Id private UUID id;

    @Column(name = "pseudonymous_code", nullable = false, unique = true, length = 32)
    private String pseudonymousCode;

    @Column(name = "invite_id", nullable = false, unique = true)
    private UUID inviteId;

    @Column(name = "assigned_group", nullable = false, length = 1)
    private String assignedGroup;

    @Column(name = "consented_at")
    private Instant consentedAt;

    @Column(name = "consent_version", length = 16)
    private String consentVersion;

    @Column(name = "pre_quiz_score")
    private Integer preQuizScore;

    @Column(name = "pre_quiz_completed_at")
    private Instant preQuizCompletedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StudyParticipantEntity() {}

    public StudyParticipantEntity(
            UUID id,
            String pseudonymousCode,
            UUID inviteId,
            String assignedGroup,
            Instant createdAt) {
        this.id = id;
        this.pseudonymousCode = pseudonymousCode;
        this.inviteId = inviteId;
        this.assignedGroup = assignedGroup;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getPseudonymousCode() {
        return pseudonymousCode;
    }

    public UUID getInviteId() {
        return inviteId;
    }

    public String getAssignedGroup() {
        return assignedGroup;
    }

    public void setAssignedGroup(String assignedGroup) {
        this.assignedGroup = assignedGroup;
    }

    public Instant getConsentedAt() {
        return consentedAt;
    }

    public void setConsentedAt(Instant consentedAt) {
        this.consentedAt = consentedAt;
    }

    public String getConsentVersion() {
        return consentVersion;
    }

    public void setConsentVersion(String consentVersion) {
        this.consentVersion = consentVersion;
    }

    public Integer getPreQuizScore() {
        return preQuizScore;
    }

    public void setPreQuizScore(Integer preQuizScore) {
        this.preQuizScore = preQuizScore;
    }

    public Instant getPreQuizCompletedAt() {
        return preQuizCompletedAt;
    }

    public void setPreQuizCompletedAt(Instant preQuizCompletedAt) {
        this.preQuizCompletedAt = preQuizCompletedAt;
    }
}
