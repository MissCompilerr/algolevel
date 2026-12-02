package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "quiz_questions")
public class QuizQuestionEntity {

    @Id private UUID id;

    @Column(name = "algorithm_version_id", nullable = false)
    private UUID algorithmVersionId;

    @Column(name = "question_key", nullable = false, length = 64)
    private String questionKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String options;

    @Column(name = "correct_option_key", nullable = false, length = 16)
    private String correctOptionKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false, length = 16)
    private String difficulty;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected QuizQuestionEntity() {}

    public QuizQuestionEntity(
            UUID id,
            UUID algorithmVersionId,
            String questionKey,
            String prompt,
            String options,
            String correctOptionKey,
            String explanation,
            String difficulty,
            int sortOrder) {
        this.id = id;
        this.algorithmVersionId = algorithmVersionId;
        this.questionKey = questionKey;
        this.prompt = prompt;
        this.options = options;
        this.correctOptionKey = correctOptionKey;
        this.explanation = explanation;
        this.difficulty = difficulty;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAlgorithmVersionId() {
        return algorithmVersionId;
    }

    public String getQuestionKey() {
        return questionKey;
    }

    public String getPrompt() {
        return prompt;
    }

    public String getOptions() {
        return options;
    }

    public String getCorrectOptionKey() {
        return correctOptionKey;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
