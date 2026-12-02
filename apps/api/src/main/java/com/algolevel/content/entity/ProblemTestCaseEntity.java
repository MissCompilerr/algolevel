package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "problem_test_cases")
public class ProblemTestCaseEntity {

    @Id private UUID id;

    @Column(name = "practice_problem_id", nullable = false)
    private UUID practiceProblemId;

    @Column(nullable = false, length = 120)
    private String label;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_payload", nullable = false)
    private String inputPayload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "expected_output", nullable = false)
    private String expectedOutput;

    @Column(name = "is_hidden", nullable = false)
    private boolean hidden;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ProblemTestCaseEntity() {}

    public ProblemTestCaseEntity(
            UUID id,
            UUID practiceProblemId,
            String label,
            String inputPayload,
            String expectedOutput,
            boolean hidden,
            int sortOrder) {
        this.id = id;
        this.practiceProblemId = practiceProblemId;
        this.label = label;
        this.inputPayload = inputPayload;
        this.expectedOutput = expectedOutput;
        this.hidden = hidden;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPracticeProblemId() {
        return practiceProblemId;
    }

    public String getLabel() {
        return label;
    }

    public String getInputPayload() {
        return inputPayload;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public boolean isHidden() {
        return hidden;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
