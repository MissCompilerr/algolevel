package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "levels")
public class LevelEntity {

    @Id private UUID id;

    @Column(name = "world_id", nullable = false)
    private UUID worldId;

    @Column(name = "algorithm_id", nullable = false)
    private UUID algorithmId;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LevelEntity() {}

    public LevelEntity(
            UUID id,
            UUID worldId,
            UUID algorithmId,
            String slug,
            String title,
            int sortOrder,
            Instant createdAt) {
        this.id = id;
        this.worldId = worldId;
        this.algorithmId = algorithmId;
        this.slug = slug;
        this.title = title;
        this.sortOrder = sortOrder;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getWorldId() {
        return worldId;
    }

    public void setWorldId(UUID worldId) {
        this.worldId = worldId;
    }

    public UUID getAlgorithmId() {
        return algorithmId;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
