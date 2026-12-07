package com.algolevel.practice.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PracticeProblemDetailDto(
        UUID id,
        String algorithmSlug,
        String slug,
        String title,
        String difficulty,
        String promptMd,
        String inputFormat,
        String outputFormat,
        List<String> constraints,
        Map<String, String> starterCode,
        List<SampleTestDto> sampleTests,
        int hintCount,
        List<Integer> unlockedHints,
        boolean solutionUnlocked,
        String status,
        int attempts,
        int failedAttempts,
        String verificationLevel) {

    public record SampleTestDto(String label, Object input, Object expectedOutput) {}
}
