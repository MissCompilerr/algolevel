package com.algolevel.content.controller;

import com.algolevel.common.cache.CacheProperties;
import com.algolevel.common.dto.ApiResponse;
import com.algolevel.content.dto.AlgorithmDetailResponse;
import com.algolevel.content.dto.AlgorithmPracticeResponse;
import com.algolevel.content.dto.AlgorithmQuizResponse;
import com.algolevel.content.dto.LevelSummary;
import com.algolevel.content.dto.WorldSummary;
import com.algolevel.content.service.ContentQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(
        name = "Content",
        description = "Public curriculum worlds, levels, algorithms, quizzes, and practice")
public class ContentPublicController {

    private final ContentQueryService contentQueryService;
    private final CacheProperties cacheProperties;

    public ContentPublicController(
            ContentQueryService contentQueryService,
            ObjectProvider<CacheProperties> cachePropertiesProvider) {
        this.contentQueryService = contentQueryService;
        this.cacheProperties =
                cachePropertiesProvider != null ? cachePropertiesProvider.getIfAvailable() : null;
    }

    @GetMapping("/worlds")
    @Operation(summary = "List published learning worlds")
    public ResponseEntity<ApiResponse<List<WorldSummary>>> listWorlds() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, publicEdgeCacheHeader())
                .body(ApiResponse.ok(contentQueryService.listWorlds()));
    }

    @GetMapping("/worlds/{slug}/levels")
    @Operation(summary = "List ordered levels and prerequisites for a world")
    public ResponseEntity<ApiResponse<List<LevelSummary>>> listWorldLevels(
            @PathVariable String slug) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, publicEdgeCacheHeader())
                .body(ApiResponse.ok(contentQueryService.listWorldLevels(slug)));
    }

    @GetMapping("/algorithms/{slug}")
    @Operation(summary = "Get the published version of an algorithm")
    public ResponseEntity<ApiResponse<AlgorithmDetailResponse>> getAlgorithm(
            @PathVariable String slug) {
        AlgorithmDetailResponse detail = contentQueryService.getPublishedAlgorithm(slug);
        return ResponseEntity.ok()
                .eTag(detail.contentHash())
                .header(HttpHeaders.CACHE_CONTROL, publicEdgeCacheHeader())
                .body(ApiResponse.ok(detail));
    }

    private String publicEdgeCacheHeader() {
        if (cacheProperties != null && cacheProperties.isEdgeHeadersEnabled()) {
            return "public, s-maxage="
                    + cacheProperties.getEdgeSMaxAgeSeconds()
                    + ", stale-while-revalidate="
                    + cacheProperties.getEdgeStaleWhileRevalidateSeconds();
        }
        return CacheControl.noCache().getHeaderValue();
    }

    @GetMapping("/algorithms/{slug}/quiz")
    @Operation(summary = "Get quiz questions for an algorithm (server-side answers omitted)")
    public ResponseEntity<ApiResponse<AlgorithmQuizResponse>> getAlgorithmQuiz(
            @PathVariable String slug) {
        AlgorithmQuizResponse quiz = contentQueryService.getAlgorithmQuiz(slug);
        return ResponseEntity.ok()
                .eTag(quiz.versionId().toString())
                .cacheControl(CacheControl.noCache())
                .body(ApiResponse.ok(quiz));
    }

    @GetMapping("/algorithms/{slug}/practice")
    @Operation(summary = "Get practice problems, hints, and sample test cases for an algorithm")
    public ResponseEntity<ApiResponse<AlgorithmPracticeResponse>> getAlgorithmPractice(
            @PathVariable String slug) {
        AlgorithmPracticeResponse practice = contentQueryService.getAlgorithmPractice(slug);
        return ResponseEntity.ok()
                .eTag(practice.versionId().toString())
                .cacheControl(CacheControl.noCache())
                .body(ApiResponse.ok(practice));
    }
}
