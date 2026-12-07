package com.algolevel.practice.dto;

import java.util.UUID;

public record PracticeProblemSummaryDto(
        UUID id,
        String slug,
        String title,
        String difficulty,
        int sortOrder,
        String status,
        int attempts,
        int failedAttempts,
        String verificationLevel) {}
