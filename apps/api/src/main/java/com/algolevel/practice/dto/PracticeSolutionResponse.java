package com.algolevel.practice.dto;

import java.util.Map;
import java.util.UUID;

public record PracticeSolutionResponse(
        UUID problemId, String slug, Map<String, String> solutions) {}
