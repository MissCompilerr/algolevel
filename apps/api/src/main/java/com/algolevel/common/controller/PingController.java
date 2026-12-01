package com.algolevel.common.controller;

import com.algolevel.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "System Health", description = "System liveness, ping, and configuration verification")
public class PingController {

    @GetMapping("/ping")
    @Operation(
            summary = "Ping backend API",
            description = "Lightweight ping endpoint for frontend connectivity status check")
    public ResponseEntity<ApiResponse<Map<String, String>>> ping() {
        return ResponseEntity.ok(
                ApiResponse.ok(
                        Map.of(
                                "status", "UP",
                                "service", "algolevel-api",
                                "version", "v1")));
    }
}
