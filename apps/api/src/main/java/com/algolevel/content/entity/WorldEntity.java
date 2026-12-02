package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "worlds")
public class WorldEntity {

    @Id private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String slug;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "sort_order", nullable = false, unique = true)
    private int sortOrder;

    @Column(name = "is_published", nullable = false)
    private boolean published = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WorldEntity() {}

    public WorldEntity(
            UUID id,
            String slug,
            String title,
            String description,
            int sortOrder,
            boolean published,
            Instant createdAt) {
        this.id = id;
        this.slug = slug;
        this.title = title;
        this.description = description;
        this.sortOrder = sortOrder;
        this.published = published;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isPublished() {
        return published;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
