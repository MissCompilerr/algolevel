package com.algolevel.content.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

/**
 * Public algorithm detail projection. Deliberately omits quiz answers and reference solution
 * internals.
 */
public record AlgorithmDetailResponse(
        UUID algorithmId,
        UUID versionId,
        int versionNumber,
        String slug,
        String title,
        String worldSlug,
        String category,
        String difficulty,
        String contentHash,
        String reviewedBy,
        JsonNode identity,
        JsonNode concept,
        JsonNode visualization,
        JsonNode code,
        JsonNode learnInLanguages) {}
