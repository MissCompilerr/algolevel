package com.algolevel.practice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PracticeSubmitRequest(
        @NotBlank String language,
        @NotBlank @Size(max = 65536) String code,
        String idempotencyKey) {}
