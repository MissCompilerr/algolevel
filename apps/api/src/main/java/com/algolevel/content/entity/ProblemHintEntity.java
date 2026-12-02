package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "problem_hints")
public class ProblemHintEntity {

    @Id private UUID id;

    @Column(name = "practice_problem_id", nullable = false)
    private UUID practiceProblemId;

    @Column(name = "hint_text", nullable = false, columnDefinition = "TEXT")
    private String hintText;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ProblemHintEntity() {}

    public ProblemHintEntity(UUID id, UUID practiceProblemId, String hintText, int sortOrder) {
        this.id = id;
        this.practiceProblemId = practiceProblemId;
        this.hintText = hintText;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPracticeProblemId() {
        return practiceProblemId;
    }

    public String getHintText() {
        return hintText;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
