package com.algolevel.content.dto;

import java.util.List;
import java.util.UUID;

public record LevelProgressMeta(
        UUID levelId,
        String levelSlug,
        String title,
        UUID worldId,
        String worldSlug,
        UUID algorithmId,
        String algorithmSlug,
        UUID publishedVersionId,
        String category,
        String difficulty,
        int sortOrder,
        List<UUID> prerequisiteLevelIds,
        List<String> prerequisiteSlugs) {}
