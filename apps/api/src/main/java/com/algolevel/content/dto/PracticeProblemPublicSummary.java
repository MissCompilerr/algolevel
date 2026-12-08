package com.algolevel.content.dto;

import java.util.UUID;

public record PracticeProblemPublicSummary(
        UUID problemId,
        UUID algorithmId,
        String algorithmSlug,
        String slug,
        String title,
        String difficulty,
        int sortOrder) {}
