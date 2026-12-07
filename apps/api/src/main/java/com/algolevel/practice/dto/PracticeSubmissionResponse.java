package com.algolevel.practice.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PracticeSubmissionResponse(
        UUID id,
        UUID problemId,
        String language,
        String verdict,
        String verificationLevel,
        boolean countsForXp,
        Integer runtimeMs,
        int passedCount,
        int totalCount,
        String errorDetail,
        SampleFailureDto firstFailingSample,
        List<TestVerdictDto> testResults,
        Instant createdAt) {

    public record SampleFailureDto(
            String label, String input, String expectedOutput, String actualOutput) {}

    public record TestVerdictDto(
            int testIndex, boolean isSample, String verdict, long runtimeMs) {}
}
