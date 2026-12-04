package com.algolevel.quiz.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "quiz_attempts")
public class QuizAttemptEntity {

    @Id private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "anonymous_id", length = 128)
    private String anonymousId;

    @Column(name = "algorithm_id", nullable = false)
    private UUID algorithmId;

    @Column(name = "algorithm_version_id", nullable = false)
    private UUID algorithmVersionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "question_order", nullable = false, columnDefinition = "jsonb")
    private String questionOrder;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "option_orders", nullable = false, columnDefinition = "jsonb")
    private String optionOrders;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    private Integer score;

    @Column(name = "correct_count")
    private Integer correctCount;

    @Column(name = "total_questions", nullable = false)
    private int totalQuestions;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    protected QuizAttemptEntity() {}

    public QuizAttemptEntity(
            UUID id,
            UUID userId,
            String anonymousId,
            UUID algorithmId,
            UUID algorithmVersionId,
            String questionOrder,
            String optionOrders,
            Instant startedAt,
            Instant expiresAt,
            int totalQuestions) {
        this.id = id;
        this.userId = userId;
        this.anonymousId = anonymousId;
        this.algorithmId = algorithmId;
        this.algorithmVersionId = algorithmVersionId;
        this.questionOrder = questionOrder;
        this.optionOrders = optionOrders;
        this.startedAt = startedAt;
        this.expiresAt = expiresAt;
        this.totalQuestions = totalQuestions;
        this.status = "ACTIVE";
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getAnonymousId() {
        return anonymousId;
    }

    public void setAnonymousId(String anonymousId) {
        this.anonymousId = anonymousId;
    }

    public UUID getAlgorithmId() {
        return algorithmId;
    }

    public UUID getAlgorithmVersionId() {
        return algorithmVersionId;
    }

    public String getQuestionOrder() {
        return questionOrder;
    }

    public String getOptionOrders() {
        return optionOrders;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public Integer getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(Integer correctCount) {
        this.correctCount = correctCount;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
}
