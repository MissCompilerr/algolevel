package com.algolevel.admin.controller;

import com.algolevel.admin.dto.AdminAnalyticsDtos.AdminAnalyticsDashboardResponse;
import com.algolevel.admin.service.AdminAnalyticsService;
import com.algolevel.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@Tag(name = "Admin Analytics", description = "Admin-only learning funnel and study statistics")
public class AdminAnalyticsController {

    private final AdminAnalyticsService adminAnalyticsService;

    public AdminAnalyticsController(AdminAnalyticsService adminAnalyticsService) {
        this.adminAnalyticsService = adminAnalyticsService;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Fetch funnel, debug, practice, drop-off, and study comparison metrics")
    public ApiResponse<AdminAnalyticsDashboardResponse> getDashboard() {
        return ApiResponse.ok(adminAnalyticsService.getDashboard());
    }

    @GetMapping(value = "/study.csv", produces = "text/csv")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Export pseudonymous study participant table as CSV")
    public ResponseEntity<String> exportStudyCsv() {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"algolevel-study-pseudonymous.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=utf-8"))
                .body(adminAnalyticsService.exportStudyCsv());
    }
}
