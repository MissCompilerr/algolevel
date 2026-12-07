package com.algolevel.content.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PracticeProblemSpec(
        UUID problemId,
        UUID algorithmId,
        String algorithmSlug,
        String slug,
        String title,
        String difficulty,
        String promptMd,
        String inputFormat,
        String outputFormat,
        List<String> constraints,
        Map<String, String> starterCode,
        Map<String, String> referenceSolution,
        int sortOrder,
        List<String> hints,
        List<PracticeTestCaseSpec> testCases) {

    public record PracticeTestCaseSpec(
            UUID id,
            String label,
            JsonNode input,
            JsonNode expectedOutput,
            boolean isHidden,
            int sortOrder) {}
}
