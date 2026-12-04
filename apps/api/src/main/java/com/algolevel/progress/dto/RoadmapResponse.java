package com.algolevel.progress.dto;

import java.util.UUID;

public record RoadmapResponse(
        String algorithmSlug,
        String title,
        String worldSlug,
        UUID publishedVersionId,
        UUID earnedVersionId,
        boolean contentUpdated,
        String status,
        int stars,
        int bestScore,
        StageFlags stages,
        String nextStage) {

    public record StageFlags(
            boolean conceptDone,
            boolean visualizeDone,
            boolean codeDone,
            boolean practiceDone,
            boolean quizDone) {}
}
