package com.algolevel.content.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.content.dto.ContentSyncReport;
import com.algolevel.content.dto.ContentVersionSummary;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.content.service.ContentSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/content")
@Tag(name = "Content Admin", description = "Editor/admin content sync and version history")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('CONTENT_EDITOR', 'ADMIN')")
public class ContentAdminController {

    private final ContentSyncService contentSyncService;
    private final ContentQueryService contentQueryService;

    public ContentAdminController(
            ContentSyncService contentSyncService, ContentQueryService contentQueryService) {
        this.contentSyncService = contentSyncService;
        this.contentQueryService = contentQueryService;
    }

    @PostMapping("/sync")
    @Operation(summary = "Validate and idempotently sync content/algorithms/*.json into PostgreSQL")
    public ResponseEntity<ApiResponse<ContentSyncReport>> syncContent(
            Authentication authentication) {
        String actor =
                authentication != null && authentication.getPrincipal() != null
                        ? authentication.getPrincipal().toString()
                        : "unknown";
        return ResponseEntity.ok(
                ApiResponse.ok(contentSyncService.syncFromConfiguredDirectory(actor)));
    }

    @GetMapping("/versions")
    @Operation(summary = "List all algorithm content versions across statuses")
    public ResponseEntity<ApiResponse<List<ContentVersionSummary>>> listVersions() {
        return ResponseEntity.ok(ApiResponse.ok(contentQueryService.listAllVersions()));
    }
}
