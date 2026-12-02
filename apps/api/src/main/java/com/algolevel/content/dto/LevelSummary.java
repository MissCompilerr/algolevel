package com.algolevel.content.dto;

import java.util.List;
import java.util.UUID;

public record LevelSummary(
        UUID id,
        String slug,
        String title,
        String algorithmSlug,
        String category,
        String difficulty,
        int sortOrder,
        List<String> prerequisites) {}
