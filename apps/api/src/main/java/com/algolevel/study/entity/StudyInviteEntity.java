package com.algolevel.study.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "study_invites")
public class StudyInviteEntity {

    @Id private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "intended_group", length = 1)
    private String intendedGroup;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StudyInviteEntity() {}

    public StudyInviteEntity(
            UUID id,
            String code,
            String intendedGroup,
            UUID createdBy,
            Instant expiresAt,
            Instant createdAt) {
        this.id = id;
        this.code = code;
        this.intendedGroup = intendedGroup;
        this.createdBy = createdBy;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getIntendedGroup() {
        return intendedGroup;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(Instant usedAt) {
        this.usedAt = usedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
