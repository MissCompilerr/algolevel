package com.algolevel.study.controller;

import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.exception.DomainException;
import com.algolevel.study.dto.StudyDtos.PreQuizResult;
import com.algolevel.study.dto.StudyDtos.RedeemInviteRequest;
import com.algolevel.study.dto.StudyDtos.StudyConsentRequest;
import com.algolevel.study.dto.StudyDtos.StudyFeedbackRequest;
import com.algolevel.study.dto.StudyDtos.StudyParticipantState;
import com.algolevel.study.dto.StudyDtos.StudyParticipantSummary;
import com.algolevel.study.dto.StudyDtos.StudyQuestionPublic;
import com.algolevel.study.dto.StudyDtos.StudyQuizResult;
import com.algolevel.study.dto.StudyDtos.StudyQuizSubmitRequest;
import com.algolevel.study.dto.StudyDtos.StudySessionResponse;
import com.algolevel.study.service.StudyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/study")
@Tag(name = "Study", description = "Controlled study invite, consent, pre-quiz, and timed session")
public class StudyController {

    private final StudyService studyService;

    public StudyController(StudyService studyService) {
        this.studyService = studyService;
    }

    @PostMapping("/invites/redeem")
    @Operation(summary = "Redeem a single-use study invite code")
    public ApiResponse<StudyParticipantSummary> redeemInvite(
            @Valid @RequestBody RedeemInviteRequest body) {
        return ApiResponse.ok(studyService.redeemInvite(body.code()));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current study participant profile and sessions")
    public ApiResponse<StudyParticipantState> getMyState(
            @RequestHeader("X-Study-Participant") String participantHeader) {
        return ApiResponse.ok(studyService.getParticipantState(parseUuid(participantHeader)));
    }

    @PostMapping("/consent")
    @Operation(summary = "Record explicit informed consent for the study")
    public ApiResponse<StudyParticipantSummary> recordConsent(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @Valid @RequestBody StudyConsentRequest body) {
        return ApiResponse.ok(
                studyService.recordConsent(parseUuid(participantHeader), body.consentVersion()));
    }

    @GetMapping("/pre-quiz")
    @Operation(summary = "Get study pre-quiz questions (without answers)")
    public ApiResponse<List<StudyQuestionPublic>> getPreQuiz(
            @RequestHeader("X-Study-Participant") String participantHeader) {
        return ApiResponse.ok(studyService.getPreQuiz(parseUuid(participantHeader)));
    }

    @PostMapping("/pre-quiz/submit")
    @Operation(summary = "Submit pre-quiz and receive stratified group assignment")
    public ApiResponse<PreQuizResult> submitPreQuiz(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @Valid @RequestBody StudyQuizSubmitRequest body) {
        return ApiResponse.ok(
                studyService.submitPreQuiz(parseUuid(participantHeader), body.answers()));
    }

    @PostMapping("/sessions/{algorithmSlug}/start")
    @Operation(summary = "Start server-timed learning session for a study algorithm")
    public ApiResponse<StudySessionResponse> startSession(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @PathVariable String algorithmSlug) {
        return ApiResponse.ok(
                studyService.startSession(parseUuid(participantHeader), algorithmSlug));
    }

    @PostMapping("/sessions/{algorithmSlug}/end-learning")
    @Operation(summary = "Mark learning phase complete and transition to study quiz")
    public ApiResponse<StudySessionResponse> endLearning(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @PathVariable String algorithmSlug) {
        return ApiResponse.ok(
                studyService.endLearning(parseUuid(participantHeader), algorithmSlug));
    }

    @GetMapping("/sessions/{algorithmSlug}/quiz")
    @Operation(summary = "Get study quiz questions (without answers)")
    public ApiResponse<List<StudyQuestionPublic>> getStudyQuiz(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @PathVariable String algorithmSlug) {
        return ApiResponse.ok(
                studyService.getStudyQuiz(parseUuid(participantHeader), algorithmSlug));
    }

    @PostMapping("/sessions/{algorithmSlug}/quiz/submit")
    @Operation(summary = "Submit study quiz attempt (server clock measures time-to-pass)")
    public ApiResponse<StudyQuizResult> submitStudyQuiz(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @PathVariable String algorithmSlug,
            @Valid @RequestBody StudyQuizSubmitRequest body) {
        return ApiResponse.ok(
                studyService.submitStudyQuiz(
                        parseUuid(participantHeader), algorithmSlug, body.answers()));
    }

    @PostMapping("/sessions/{algorithmSlug}/feedback")
    @Operation(summary = "Submit post-quiz confidence rating and optional comment")
    public ApiResponse<Void> submitFeedback(
            @RequestHeader("X-Study-Participant") String participantHeader,
            @PathVariable String algorithmSlug,
            @Valid @RequestBody StudyFeedbackRequest body) {
        studyService.submitFeedback(
                parseUuid(participantHeader),
                algorithmSlug,
                body.confidenceRating(),
                body.feedback());
        return ApiResponse.ok(null);
    }

    private UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw.trim());
        } catch (Exception ex) {
            throw new DomainException(
                    "Invalid X-Study-Participant UUID",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_STUDY_PARTICIPANT");
        }
    }
}
