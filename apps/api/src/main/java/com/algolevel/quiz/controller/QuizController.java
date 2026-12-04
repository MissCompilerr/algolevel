package com.algolevel.quiz.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.security.ProgressActorResolver;
import com.algolevel.quiz.dto.QuizAttemptStartResponse;
import com.algolevel.quiz.dto.QuizSubmitRequest;
import com.algolevel.quiz.dto.QuizSubmitResponse;
import com.algolevel.quiz.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quizzes")
@Tag(name = "Quizzes", description = "Server-shuffled quiz attempts and server-side grading")
public class QuizController {

    private final QuizService quizService;
    private final ProgressActorResolver actorResolver;

    public QuizController(QuizService quizService, ProgressActorResolver actorResolver) {
        this.quizService = quizService;
        this.actorResolver = actorResolver;
    }

    @PostMapping("/{algorithmSlug}/attempts")
    @Operation(
            summary =
                    "Start (or resume) a quiz attempt with shuffled questions/options and zero"
                            + " answers")
    public ApiResponse<QuizAttemptStartResponse> startAttempt(
            @PathVariable String algorithmSlug,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(quizService.startAttempt(algorithmSlug, actor));
    }

    @PostMapping("/attempts/{id}/submit")
    @Operation(summary = "Submit quiz answers for idempotent server-side grading")
    public ApiResponse<QuizSubmitResponse> submitAttempt(
            @PathVariable UUID id,
            @Valid @RequestBody QuizSubmitRequest body,
            Authentication authentication,
            HttpServletRequest request) {
        ProgressActor actor = actorResolver.resolveRequired(authentication, request);
        return ApiResponse.ok(quizService.submitAttempt(id, body, actor));
    }
}
