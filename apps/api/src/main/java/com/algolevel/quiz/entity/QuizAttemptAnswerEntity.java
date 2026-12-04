package com.algolevel.quiz.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "quiz_attempt_answers")
public class QuizAttemptAnswerEntity {

    @Id private UUID id;

    @Column(name = "attempt_id", nullable = false)
    private UUID attemptId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(name = "selected_option_key", nullable = false, length = 32)
    private String selectedOptionKey;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    protected QuizAttemptAnswerEntity() {}

    public QuizAttemptAnswerEntity(
            UUID id, UUID attemptId, UUID questionId, String selectedOptionKey, boolean correct) {
        this.id = id;
        this.attemptId = attemptId;
        this.questionId = questionId;
        this.selectedOptionKey = selectedOptionKey;
        this.correct = correct;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAttemptId() {
        return attemptId;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public String getSelectedOptionKey() {
        return selectedOptionKey;
    }

    public boolean isCorrect() {
        return correct;
    }
}
