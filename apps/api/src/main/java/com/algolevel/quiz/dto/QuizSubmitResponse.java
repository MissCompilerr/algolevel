package com.algolevel.quiz.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record QuizSubmitResponse(
        UUID attemptId,
        String algorithmSlug,
        int score,
        int correctCount,
        int totalQuestions,
        int starsEarned,
        int totalStars,
        boolean passed,
        boolean alreadySubmitted,
        Instant submittedAt,
        List<QuestionReview> review,
        List<String> unlockedLevels) {

    public record QuestionReview(
            UUID questionId,
            String prompt,
            String selectedOptionKey,
            String correctOptionKey,
            boolean isCorrect,
            String explanation) {}
}
