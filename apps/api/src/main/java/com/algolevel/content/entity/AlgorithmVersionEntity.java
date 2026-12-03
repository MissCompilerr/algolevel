package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "algorithm_versions")
public class AlgorithmVersionEntity {

    @Id private UUID id;

    @Column(name = "algorithm_id", nullable = false)
    private UUID algorithmId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false, length = 16)
    private String status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String body;

    @Column(name = "reviewed_by", length = 120)
    private String reviewedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected AlgorithmVersionEntity() {}

    public AlgorithmVersionEntity(
            UUID id,
            UUID algorithmId,
            int versionNumber,
            String title,
            String contentHash,
            String status,
            String body,
            String reviewedBy,
            Instant createdAt,
            Instant publishedAt) {
        this.id = id;
        this.algorithmId = algorithmId;
        this.versionNumber = versionNumber;
        this.title = title;
        this.contentHash = contentHash;
        this.status = status;
        this.body = body;
        this.reviewedBy = reviewedBy;
        this.createdAt = createdAt;
        this.publishedAt = publishedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAlgorithmId() {
        return algorithmId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getTitle() {
        return title;
    }

    public String getContentHash() {
        return contentHash;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getBody() {
        return body;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
