package com.algolevel.admin.dto;

import java.util.List;

public final class AdminAnalyticsDtos {

    private AdminAnalyticsDtos() {}

    public record FunnelRow(
            String algorithm,
            long vizOpened,
            long vizCompleted,
            long quizStarted,
            long quizPassed,
            long levelCompleted) {}

    public record DebugUsageRow(
            String algorithm, long debugRuns, long debugErrors, long divergenceShown) {}

    public record PracticeSummaryRow(
            String algorithm,
            long problemsOpened,
            long sampleRuns,
            long submissions,
            long selfVerifiedSolves,
            long serverVerifiedSolves,
            long hintsUnlocked) {}

    public record DropoffRow(String lastEventName, long sessionsEnded) {}

    public record StudyParticipantRow(
            String pseudonymousCode,
            String assignedGroup,
            Integer preQuizScore,
            String algorithmSlug,
            String status,
            Long timeToPassSeconds,
            Integer firstAttemptScore,
            int attemptsCount,
            Integer confidenceRating) {}

    public record GroupSummary(
            String group,
            int n,
            int passedCount,
            double completionRate,
            Double medianTimeSeconds,
            Double meanTimeSeconds,
            Double iqrSeconds) {}

    public record StudyComparisonStats(
            GroupSummary groupA,
            GroupSummary groupB,
            Double medianDiffSeconds,
            Double bootstrapCiLowSeconds,
            Double bootstrapCiHighSeconds,
            Double mannWhitneyU,
            Double pValueApprox,
            boolean smallSampleWarning,
            String notice) {}

    public record AdminAnalyticsDashboardResponse(
            List<FunnelRow> funnel,
            List<DebugUsageRow> debugUsage,
            List<PracticeSummaryRow> practiceSummary,
            List<DropoffRow> dropoff,
            StudyComparisonStats studyStats,
            List<StudyParticipantRow> studyRows) {}
}
