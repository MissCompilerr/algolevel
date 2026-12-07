package com.algolevel.practice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PracticeSelfVerifyRequest(
        @NotBlank String language,
        @NotBlank @Size(max = 65536) String code,
        boolean passed,
        String idempotencyKey) {}
