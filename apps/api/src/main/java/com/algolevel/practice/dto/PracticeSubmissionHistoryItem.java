package com.algolevel.practice.dto;

import java.time.Instant;
import java.util.UUID;

public record PracticeSubmissionHistoryItem(
        UUID id,
        String language,
        String code,
        String verdict,
        String verificationLevel,
        boolean countsForXp,
        Integer runtimeMs,
        int passedCount,
        int totalCount,
        Instant createdAt) {}
