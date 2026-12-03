package com.algolevel.content.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;

public record AlgorithmPracticeResponse(
        String algorithmSlug,
        UUID versionId,
        int versionNumber,
        List<PracticeProblemPublicDto> problems) {

    public record PracticeProblemPublicDto(
            UUID id,
            String slug,
            String title,
            String difficulty,
            String promptMd,
            JsonNode starterCode,
            List<String> hints,
            List<SampleTestCaseDto> sampleTestCases) {}

    public record SampleTestCaseDto(
            UUID id, String label, JsonNode input, JsonNode expectedOutput) {}
}
