package com.algolevel.study.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StudyDtos {

    private StudyDtos() {}

    public record GenerateInvitesRequest(
            @Min(1) @Max(100) int count,
            @Min(1) @Max(90) int expiresInDays,
            String intendedGroup) {}

    public record InviteSummary(
            UUID id, String code, String intendedGroup, Instant expiresAt, Instant usedAt) {}

    public record RedeemInviteRequest(@NotBlank String code) {}

    public record StudyConsentRequest(@NotBlank String consentVersion) {}

    public record StudyParticipantSummary(
            UUID participantId,
            String pseudonymousCode,
            String assignedGroup,
            Instant consentedAt,
            String consentVersion,
            Integer preQuizScore,
            Instant preQuizCompletedAt) {}

    public record StudyQuestionPublic(
            String id, String algorithmSlug, String prompt, List<StudyOption> options) {}

    public record StudyOption(String key, String text) {}

    public record StudyQuizSubmitRequest(@NotNull Map<String, String> answers) {}

    public record PreQuizResult(
            int score, int totalQuestions, int correctCount, String assignedGroup) {}

    public record StudySessionResponse(
            UUID sessionId,
            String algorithmSlug,
            String status,
            Instant startedAt,
            Instant learningEndedAt,
            Instant passedAt,
            int attemptsCount,
            Integer firstAttemptScore,
            Integer passingScore,
            Long timeToPassSeconds,
            String assignedGroup) {}

    public record StudyQuizResult(
            int score,
            boolean passed,
            int attemptsCount,
            int maxAttempts,
            String status,
            Long timeToPassSeconds) {}

    public record StudyFeedbackRequest(@Min(1) @Max(5) int confidenceRating, String feedback) {}

    public record StudyParticipantState(
            StudyParticipantSummary participant, List<StudySessionResponse> sessions) {}
}
