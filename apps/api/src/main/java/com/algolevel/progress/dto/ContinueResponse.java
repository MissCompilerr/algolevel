package com.algolevel.progress.dto;

public record ContinueResponse(
        boolean hasProgress,
        String algorithmSlug,
        String title,
        String worldSlug,
        String nextStage,
        int stars,
        String status) {}
