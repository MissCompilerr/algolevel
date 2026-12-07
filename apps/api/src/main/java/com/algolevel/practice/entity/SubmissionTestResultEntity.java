package com.algolevel.practice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "submission_test_results")
public class SubmissionTestResultEntity {

    @Id private UUID id;

    @Column(name = "submission_id", nullable = false)
    private UUID submissionId;

    @Column(name = "test_case_id")
    private UUID testCaseId;

    @Column(name = "test_index", nullable = false)
    private int testIndex;

    @Column(name = "is_sample", nullable = false)
    private boolean isSample;

    @Column(nullable = false, length = 24)
    private String verdict;

    @Column(name = "runtime_ms")
    private Integer runtimeMs;

    protected SubmissionTestResultEntity() {}

    public SubmissionTestResultEntity(
            UUID id,
            UUID submissionId,
            UUID testCaseId,
            int testIndex,
            boolean isSample,
            String verdict,
            Integer runtimeMs) {
        this.id = id;
        this.submissionId = submissionId;
        this.testCaseId = testCaseId;
        this.testIndex = testIndex;
        this.isSample = isSample;
        this.verdict = verdict;
        this.runtimeMs = runtimeMs;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSubmissionId() {
        return submissionId;
    }

    public UUID getTestCaseId() {
        return testCaseId;
    }

    public int getTestIndex() {
        return testIndex;
    }

    public boolean isSample() {
        return isSample;
    }

    public String getVerdict() {
        return verdict;
    }

    public Integer getRuntimeMs() {
        return runtimeMs;
    }
}
