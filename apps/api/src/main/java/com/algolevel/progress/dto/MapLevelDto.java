package com.algolevel.progress.dto;

import java.util.List;

public record MapLevelDto(
        String levelSlug,
        String title,
        String algorithmSlug,
        String category,
        String difficulty,
        int sortOrder,
        List<String> prerequisites,
        String status,
        int stars,
        int bestScore,
        String nextStep,
        boolean comingSoon,
        boolean contentUpdated) {}
