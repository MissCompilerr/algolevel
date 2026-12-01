package com.algolevel.common.controller;

import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/features")
@Tag(name = "Features", description = "Dynamic feature flag resolution")
public class FeatureFlagController {

    private final FeatureFlagProperties featureProperties;

    public FeatureFlagController(FeatureFlagProperties featureProperties) {
        this.featureProperties = featureProperties;
    }

    @GetMapping
    @Operation(
            summary = "Get all platform feature flags",
            description = "Returns active feature flag configurations for the current environment")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> getFeatures() {
        return ResponseEntity.ok(ApiResponse.ok(featureProperties.getFeatures()));
    }
}
