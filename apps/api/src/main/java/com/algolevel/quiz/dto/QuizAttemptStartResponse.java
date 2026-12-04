package com.algolevel.quiz.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record QuizAttemptStartResponse(
        UUID attemptId,
        String algorithmSlug,
        UUID versionId,
        Instant startedAt,
        Instant expiresAt,
        int totalQuestions,
        List<QuizAttemptQuestionDto> questions) {

    public record QuizAttemptQuestionDto(
            UUID questionId,
            String prompt,
            String difficulty,
            List<QuizAttemptOptionDto> options) {}

    public record QuizAttemptOptionDto(String key, String text) {}
}
