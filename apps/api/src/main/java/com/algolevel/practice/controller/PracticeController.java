package com.algolevel.practice.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.security.ProgressActorResolver;
import com.algolevel.practice.dto.PracticeHintResponse;
import com.algolevel.practice.dto.PracticeProblemDetailDto;
import com.algolevel.practice.dto.PracticeProblemSummaryDto;
import com.algolevel.practice.dto.PracticeSelfVerifyRequest;
import com.algolevel.practice.dto.PracticeSolutionResponse;
import com.algolevel.practice.dto.PracticeSubmissionHistoryItem;
import com.algolevel.practice.dto.PracticeSubmissionResponse;
import com.algolevel.practice.dto.PracticeSubmitRequest;
import com.algolevel.practice.service.PracticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/practice")
@Tag(
        name = "Practice",
        description = "Practice problems, judging, self-verification, hints, and solutions")
public class PracticeController {

    private final PracticeService practiceService;
    private final ProgressActorResolver actorResolver;

    public PracticeController(
            PracticeService practiceService, ProgressActorResolver actorResolver) {
        this.practiceService = practiceService;
        this.actorResolver = actorResolver;
    }

    @GetMapping("/problems")
    @Operation(summary = "List practice problems for an algorithm with the user's solve status")
    public ApiResponse<List<PracticeProblemSummaryDto>> listProblems(
            @RequestParam("algorithm") String algorithmSlug,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.listProblems(algorithmSlug, actor));
    }

    @GetMapping("/problems/{id}")
    @Operation(
            summary =
                    "Get a practice problem statement, sample tests, and starter code (no hidden"
                            + " tests)")
    public ApiResponse<PracticeProblemDetailDto> getProblem(
            @PathVariable UUID id, Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.getProblem(id, actor));
    }

    @PostMapping("/problems/{id}/submissions")
    @Operation(summary = "Submit solution for server-side hidden-test judging")
    public ApiResponse<PracticeSubmissionResponse> submit(
            @PathVariable UUID id,
            @Valid @RequestBody PracticeSubmitRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.submit(id, body, actor));
    }

    @PostMapping("/problems/{id}/self-verify")
    @Operation(summary = "Record browser sample-test verification when judging.enabled is false")
    public ApiResponse<PracticeSubmissionResponse> selfVerify(
            @PathVariable UUID id,
            @Valid @RequestBody PracticeSelfVerifyRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.selfVerify(id, body, actor));
    }

    @GetMapping("/problems/{id}/submissions")
    @Operation(summary = "Get submission history for a practice problem")
    public ApiResponse<List<PracticeSubmissionHistoryItem>> getSubmissions(
            @PathVariable UUID id, Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.getSubmissionHistory(id, actor));
    }

    @GetMapping("/problems/{id}/hints/{level}")
    @Operation(summary = "Get an unlocked hint by level (1..3)")
    public ApiResponse<PracticeHintResponse> getHint(
            @PathVariable UUID id,
            @PathVariable int level,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.getHint(id, level, actor));
    }

    @GetMapping("/problems/{id}/solution")
    @Operation(summary = "Get reference solutions once unlocked (solved or 5 failed attempts)")
    public ApiResponse<PracticeSolutionResponse> getSolution(
            @PathVariable UUID id, Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(practiceService.getSolution(id, actor));
    }
}
