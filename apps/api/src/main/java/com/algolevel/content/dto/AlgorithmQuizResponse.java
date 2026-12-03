package com.algolevel.content.dto;

import java.util.List;
import java.util.UUID;

public record AlgorithmQuizResponse(
        String algorithmSlug,
        UUID versionId,
        int versionNumber,
        List<QuizQuestionPublicDto> questions) {

    public record QuizQuestionPublicDto(
            UUID id,
            String questionKey,
            String prompt,
            List<QuizOptionDto> options,
            String difficulty,
            int sortOrder) {}

    public record QuizOptionDto(String key, String text) {}
}
