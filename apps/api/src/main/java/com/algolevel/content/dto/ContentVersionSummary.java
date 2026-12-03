package com.algolevel.content.dto;

import java.time.Instant;
import java.util.UUID;

public record ContentVersionSummary(
        UUID id,
        UUID algorithmId,
        String algorithmSlug,
        int versionNumber,
        String title,
        String contentHash,
        String status,
        String reviewedBy,
        Instant createdAt,
        Instant publishedAt) {}
