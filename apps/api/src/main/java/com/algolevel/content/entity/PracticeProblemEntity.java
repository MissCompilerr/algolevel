package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "practice_problems")
public class PracticeProblemEntity {

    @Id private UUID id;

    @Column(name = "algorithm_version_id", nullable = false)
    private UUID algorithmVersionId;

    @Column(nullable = false, length = 80)
    private String slug;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 16)
    private String difficulty;

    @Column(name = "prompt_md", nullable = false, columnDefinition = "TEXT")
    private String promptMd;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "starter_code", nullable = false)
    private String starterCode;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected PracticeProblemEntity() {}

    public PracticeProblemEntity(
            UUID id,
            UUID algorithmVersionId,
            String slug,
            String title,
            String difficulty,
            String promptMd,
            String starterCode,
            int sortOrder) {
        this.id = id;
        this.algorithmVersionId = algorithmVersionId;
        this.slug = slug;
        this.title = title;
        this.difficulty = difficulty;
        this.promptMd = promptMd;
        this.starterCode = starterCode;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAlgorithmVersionId() {
        return algorithmVersionId;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public String getPromptMd() {
        return promptMd;
    }

    public String getStarterCode() {
        return starterCode;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
