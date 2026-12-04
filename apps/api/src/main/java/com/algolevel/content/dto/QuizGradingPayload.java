package com.algolevel.content.dto;

import java.util.List;
import java.util.UUID;

public record QuizGradingPayload(
        UUID algorithmId,
        String algorithmSlug,
        UUID versionId,
        String title,
        List<QuizQuestionKey> questions) {

    public record QuizQuestionKey(
            UUID questionId,
            String questionKey,
            String prompt,
            List<AlgorithmQuizResponse.QuizOptionDto> options,
            String correctOptionKey,
            String explanation,
            String difficulty,
            int sortOrder) {}
}
