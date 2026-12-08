package com.algolevel.content.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.content.dto.CacheFlushResponse;
import com.algolevel.content.service.ContentCacheInvalidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/cache")
@Tag(name = "Cache Admin", description = "Admin-only content cache management")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class CacheAdminController {

    private final ContentCacheInvalidator cacheInvalidator;

    public CacheAdminController(ContentCacheInvalidator cacheInvalidator) {
        this.cacheInvalidator = cacheInvalidator;
    }

    @PostMapping("/flush")
    @Operation(summary = "Flush all public content caches (admin-only, audited)")
    public ResponseEntity<ApiResponse<CacheFlushResponse>> flushContentCache(
            Authentication authentication) {
        String actor =
                authentication != null && authentication.getPrincipal() != null
                        ? authentication.getPrincipal().toString()
                        : "unknown";
        int cleared = cacheInvalidator.flushAll(actor);
        return ResponseEntity.ok(ApiResponse.ok(new CacheFlushResponse(cleared)));
    }
}
