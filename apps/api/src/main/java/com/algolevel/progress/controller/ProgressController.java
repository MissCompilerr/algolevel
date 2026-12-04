package com.algolevel.progress.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.security.ProgressActorResolver;
import com.algolevel.progress.dto.ContinueResponse;
import com.algolevel.progress.dto.MapLevelDto;
import com.algolevel.progress.dto.RoadmapResponse;
import com.algolevel.progress.service.ProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/progress")
@Tag(name = "Progress", description = "Level map, roadmap stage progress, and unlock state")
public class ProgressController {

    private final ProgressService progressService;
    private final ProgressActorResolver actorResolver;

    public ProgressController(
            ProgressService progressService, ProgressActorResolver actorResolver) {
        this.progressService = progressService;
        this.actorResolver = actorResolver;
    }

    @GetMapping("/map")
    @Operation(summary = "Get levels for a world with lock status, stars, and next stage")
    public ApiResponse<List<MapLevelDto>> getMap(
            @RequestParam(defaultValue = "dsa") String world,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        return ApiResponse.ok(progressService.getMap(world, actor));
    }

    @GetMapping("/algorithms/{slug}")
    @Operation(summary = "Get per-algorithm roadmap stage status")
    public ApiResponse<RoadmapResponse> getAlgorithmRoadmap(
            @PathVariable String slug, Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        return ApiResponse.ok(progressService.getAlgorithmRoadmap(slug, actor));
    }

    @PostMapping("/algorithms/{slug}/stages/{stage}")
    @Operation(summary = "Mark a roadmap stage (concept, visualize, code, practice) as completed")
    public ApiResponse<RoadmapResponse> completeStage(
            @PathVariable String slug,
            @PathVariable String stage,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(progressService.completeStage(slug, stage, actor));
    }

    @GetMapping("/continue")
    @Operation(summary = "Get the recommended next level for Continue where you left off")
    public ApiResponse<ContinueResponse> getContinue(
            Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveOptional(authentication, request);
        return ApiResponse.ok(progressService.getContinue(actor));
    }
}
