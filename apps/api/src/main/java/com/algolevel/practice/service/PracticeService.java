package com.algolevel.practice.service;

import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.content.dto.PracticeProblemPublicSummary;
import com.algolevel.content.dto.PracticeProblemSpec;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.service.PracticeHarnessBuilder;
import com.algolevel.execution.service.PracticeJudgeService;
import com.algolevel.execution.service.SubmissionVerdict;
import com.algolevel.practice.dto.PracticeHintResponse;
import com.algolevel.practice.dto.PracticeProblemDetailDto;
import com.algolevel.practice.dto.PracticeProblemSummaryDto;
import com.algolevel.practice.dto.PracticeSelfVerifyRequest;
import com.algolevel.practice.dto.PracticeSolutionResponse;
import com.algolevel.practice.dto.PracticeSubmissionHistoryItem;
import com.algolevel.practice.dto.PracticeSubmissionResponse;
import com.algolevel.practice.dto.PracticeSubmitRequest;
import com.algolevel.practice.entity.HintUnlockEntity;
import com.algolevel.practice.entity.ProblemStatusEntity;
import com.algolevel.practice.entity.SubmissionEntity;
import com.algolevel.practice.entity.SubmissionTestResultEntity;
import com.algolevel.practice.repository.HintUnlockRepository;
import com.algolevel.practice.repository.ProblemStatusRepository;
import com.algolevel.practice.repository.SubmissionRepository;
import com.algolevel.practice.repository.SubmissionTestResultRepository;
import com.algolevel.progress.service.ProgressService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PracticeService {

    private static final String JUDGING_FLAG = "judging.enabled";
    private static final String SERVER_VERIFIED = "SERVER_VERIFIED";
    private static final String SELF_VERIFIED = "SELF_VERIFIED";

    private final ContentQueryService contentQueryService;
    private final PracticeJudgeService judgeService;
    private final PracticeRateLimitService rateLimitService;
    private final FeatureFlagProperties featureFlags;
    private final SubmissionRepository submissionRepository;
    private final SubmissionTestResultRepository testResultRepository;
    private final HintUnlockRepository hintUnlockRepository;
    private final ProblemStatusRepository problemStatusRepository;
    private final ProgressService progressService;
    private final AnalyticsEventService analyticsEventService;
    private final ObjectMapper objectMapper;

    public PracticeService(
            ContentQueryService contentQueryService,
            PracticeJudgeService judgeService,
            PracticeRateLimitService rateLimitService,
            FeatureFlagProperties featureFlags,
            SubmissionRepository submissionRepository,
            SubmissionTestResultRepository testResultRepository,
            HintUnlockRepository hintUnlockRepository,
            ProblemStatusRepository problemStatusRepository,
            ProgressService progressService,
            AnalyticsEventService analyticsEventService,
            ObjectMapper objectMapper) {
        this.contentQueryService = contentQueryService;
        this.judgeService = judgeService;
        this.rateLimitService = rateLimitService;
        this.featureFlags = featureFlags;
        this.submissionRepository = submissionRepository;
        this.testResultRepository = testResultRepository;
        this.hintUnlockRepository = hintUnlockRepository;
        this.problemStatusRepository = problemStatusRepository;
        this.progressService = progressService;
        this.analyticsEventService = analyticsEventService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<PracticeProblemSummaryDto> listProblems(String algorithmSlug, ProgressActor actor) {
        List<PracticeProblemPublicSummary> summaries =
                contentQueryService.getPublicPracticeSummaries(algorithmSlug);
        List<UUID> ids = summaries.stream().map(PracticeProblemPublicSummary::problemId).toList();
        Map<UUID, ProblemStatusEntity> statusMap = loadStatusMap(actor, ids);

        return summaries.stream()
                .map(
                        s -> {
                            ProblemStatusEntity st = statusMap.get(s.problemId());
                            return new PracticeProblemSummaryDto(
                                    s.problemId(),
                                    s.slug(),
                                    s.title(),
                                    s.difficulty(),
                                    s.sortOrder(),
                                    st != null ? st.getStatus() : "UNSOLVED",
                                    st != null ? st.getAttempts() : 0,
                                    st != null ? st.getFailedAttempts() : 0,
                                    st != null ? st.getVerificationLevel() : null);
                        })
                .toList();
    }

    @Transactional
    public PracticeProblemDetailDto getProblem(UUID problemId, ProgressActor actor) {
        PracticeProblemSpec spec = contentQueryService.getPracticeProblemById(problemId);
        ProblemStatusEntity status = findStatus(actor, problemId).orElse(null);

        List<PracticeProblemDetailDto.SampleTestDto> samples =
                spec.testCases().stream()
                        .filter(tc -> !tc.isHidden())
                        .map(
                                tc ->
                                        new PracticeProblemDetailDto.SampleTestDto(
                                                tc.label(), tc.input(), tc.expectedOutput()))
                        .toList();

        List<Integer> unlockedHints = computeUnlockedHintLevels(spec.hints().size(), status);
        boolean solutionUnlocked = isSolutionUnlocked(status);

        recordEvent(
                actor,
                "problem_opened",
                Map.of("problemSlug", spec.slug(), "algorithmSlug", spec.algorithmSlug()));

        return new PracticeProblemDetailDto(
                spec.problemId(),
                spec.algorithmSlug(),
                spec.slug(),
                spec.title(),
                spec.difficulty(),
                spec.promptMd(),
                spec.inputFormat(),
                spec.outputFormat(),
                spec.constraints(),
                spec.starterCode(),
                samples,
                spec.hints().size(),
                unlockedHints,
                solutionUnlocked,
                status != null ? status.getStatus() : "UNSOLVED",
                status != null ? status.getAttempts() : 0,
                status != null ? status.getFailedAttempts() : 0,
                status != null ? status.getVerificationLevel() : null);
    }

    @Transactional
    public PracticeSubmissionResponse submit(
            UUID problemId, PracticeSubmitRequest request, ProgressActor actor) {
        ExecutionLanguage language = ExecutionLanguage.fromSlug(request.language());
        PracticeProblemSpec spec = contentQueryService.getPracticeProblemById(problemId);

        if (!featureFlags.isEnabled(JUDGING_FLAG)) {
            return new PracticeSubmissionResponse(
                    null,
                    problemId,
                    language.slug(),
                    SubmissionVerdict.JUDGE_UNAVAILABLE.name(),
                    SERVER_VERIFIED,
                    false,
                    0,
                    0,
                    spec.testCases().size(),
                    "Judging unavailable here, run samples to check your code",
                    null,
                    List.of(),
                    Instant.now());
        }

        rateLimitService.checkSubmitLimit(actor);

        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<SubmissionEntity> existing =
                    findByIdempotency(actor, request.idempotencyKey());
            if (existing.isPresent()) {
                return toResponse(existing.get(), null, null);
            }
        }

        List<PracticeJudgeService.JudgeTestCase> judgeCases =
                spec.testCases().stream()
                        .map(
                                tc ->
                                        new PracticeJudgeService.JudgeTestCase(
                                                tc.label(),
                                                PracticeHarnessBuilder.encodeStdin(
                                                        spec.slug(), tc.input()),
                                                PracticeHarnessBuilder.formatExpected(
                                                        tc.expectedOutput()),
                                                !tc.isHidden()))
                        .toList();

        PracticeJudgeService.JudgeRunResult result =
                judgeService.judge(
                        spec.slug(),
                        language,
                        request.code(),
                        judgeCases,
                        ExecutionLimits.defaults());

        if (result.verdict() == SubmissionVerdict.JUDGE_UNAVAILABLE) {
            return new PracticeSubmissionResponse(
                    null,
                    problemId,
                    language.slug(),
                    SubmissionVerdict.JUDGE_UNAVAILABLE.name(),
                    SERVER_VERIFIED,
                    false,
                    0,
                    result.passedCount(),
                    result.totalCount(),
                    result.errorDetail(),
                    null,
                    List.of(),
                    Instant.now());
        }

        Instant now = Instant.now();
        boolean accepted = result.verdict() == SubmissionVerdict.ACCEPTED;
        SubmissionEntity sub =
                submissionRepository.save(
                        new SubmissionEntity(
                                UuidV7Generator.next(),
                                actor.userId(),
                                actor.anonymousId(),
                                problemId,
                                language.slug(),
                                request.code(),
                                result.verdict().name(),
                                SERVER_VERIFIED,
                                accepted,
                                (int) result.totalRuntimeMs(),
                                result.passedCount(),
                                result.totalCount(),
                                normalizeIdemKey(request.idempotencyKey()),
                                now));

        for (PracticeJudgeService.TestVerdictItem item : result.testResults()) {
            UUID tcId = spec.testCases().get(item.testIndex()).id();
            testResultRepository.save(
                    new SubmissionTestResultEntity(
                            UuidV7Generator.next(),
                            sub.getId(),
                            tcId,
                            item.testIndex(),
                            item.isSample(),
                            item.verdict().name(),
                            (int) item.runtimeMs()));
        }

        updateProblemStatus(actor, problemId, accepted, SERVER_VERIFIED, now);

        recordEvent(
                actor,
                "problem_submitted",
                Map.of(
                        "problemSlug", spec.slug(),
                        "language", language.slug(),
                        "verdict", result.verdict().name(),
                        "verificationLevel", SERVER_VERIFIED));

        if (accepted) {
            progressService.completeStage(spec.algorithmSlug(), "practice", actor);
            recordEvent(
                    actor,
                    "problem_solved",
                    Map.of(
                            "problemSlug", spec.slug(),
                            "language", language.slug(),
                            "verificationLevel", SERVER_VERIFIED));
        }

        PracticeSubmissionResponse.SampleFailureDto sampleFailure =
                result.firstFailingSample() != null
                        ? new PracticeSubmissionResponse.SampleFailureDto(
                                result.firstFailingSample().label(),
                                result.firstFailingSample().input(),
                                result.firstFailingSample().expectedOutput(),
                                result.firstFailingSample().actualOutput())
                        : null;

        List<PracticeSubmissionResponse.TestVerdictDto> testDtos =
                result.testResults().stream()
                        .map(
                                t ->
                                        new PracticeSubmissionResponse.TestVerdictDto(
                                                t.testIndex(),
                                                t.isSample(),
                                                t.verdict().name(),
                                                t.runtimeMs()))
                        .toList();

        return new PracticeSubmissionResponse(
                sub.getId(),
                problemId,
                sub.getLanguage(),
                sub.getVerdict(),
                sub.getVerificationLevel(),
                sub.isCountsForXp(),
                sub.getRuntimeMs(),
                sub.getPassedCount(),
                sub.getTotalCount(),
                result.errorDetail(),
                sampleFailure,
                testDtos,
                sub.getCreatedAt());
    }

    @Transactional
    public PracticeSubmissionResponse selfVerify(
            UUID problemId, PracticeSelfVerifyRequest request, ProgressActor actor) {
        ExecutionLanguage language = ExecutionLanguage.fromSlug(request.language());
        if (request.code() == null
                || request.code().isBlank()
                || request.code().getBytes(StandardCharsets.UTF_8).length
                        > ExecutionLimits.DEFAULT_MAX_CODE_BYTES) {
            throw new DomainException(
                    "Code size is invalid", HttpStatus.BAD_REQUEST, "INVALID_CODE_SIZE");
        }

        rateLimitService.checkSubmitLimit(actor);
        PracticeProblemSpec spec = contentQueryService.getPracticeProblemById(problemId);

        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<SubmissionEntity> existing =
                    findByIdempotency(actor, request.idempotencyKey());
            if (existing.isPresent()) {
                return toResponse(existing.get(), null, null);
            }
        }

        int sampleCount = (int) spec.testCases().stream().filter(tc -> !tc.isHidden()).count();
        SubmissionVerdict verdict =
                request.passed() ? SubmissionVerdict.ACCEPTED : SubmissionVerdict.WRONG_ANSWER;
        Instant now = Instant.now();

        SubmissionEntity sub =
                submissionRepository.save(
                        new SubmissionEntity(
                                UuidV7Generator.next(),
                                actor.userId(),
                                actor.anonymousId(),
                                problemId,
                                language.slug(),
                                request.code(),
                                verdict.name(),
                                SELF_VERIFIED,
                                false,
                                0,
                                request.passed() ? sampleCount : 0,
                                sampleCount,
                                normalizeIdemKey(request.idempotencyKey()),
                                now));

        updateProblemStatus(actor, problemId, request.passed(), SELF_VERIFIED, now);

        recordEvent(
                actor,
                "problem_run",
                Map.of(
                        "problemSlug", spec.slug(),
                        "language", language.slug(),
                        "passed", request.passed(),
                        "verificationLevel", SELF_VERIFIED));

        if (request.passed()) {
            progressService.completeStage(spec.algorithmSlug(), "practice", actor);
            recordEvent(
                    actor,
                    "problem_solved",
                    Map.of(
                            "problemSlug", spec.slug(),
                            "language", language.slug(),
                            "verificationLevel", SELF_VERIFIED));
        }

        return new PracticeSubmissionResponse(
                sub.getId(),
                problemId,
                sub.getLanguage(),
                sub.getVerdict(),
                sub.getVerificationLevel(),
                false,
                0,
                sub.getPassedCount(),
                sub.getTotalCount(),
                null,
                null,
                List.of(),
                sub.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<PracticeSubmissionHistoryItem> getSubmissionHistory(
            UUID problemId, ProgressActor actor) {
        contentQueryService.getPracticeProblemById(problemId);
        List<SubmissionEntity> rows =
                actor.isAuthenticated()
                        ? submissionRepository.findAllByUserIdAndProblemIdOrderByCreatedAtDesc(
                                actor.userId(), problemId)
                        : submissionRepository.findAllByAnonymousIdAndProblemIdOrderByCreatedAtDesc(
                                actor.anonymousId(), problemId);
        return rows.stream()
                .map(
                        s ->
                                new PracticeSubmissionHistoryItem(
                                        s.getId(),
                                        s.getLanguage(),
                                        s.getCode(),
                                        s.getVerdict(),
                                        s.getVerificationLevel(),
                                        s.isCountsForXp(),
                                        s.getRuntimeMs(),
                                        s.getPassedCount(),
                                        s.getTotalCount(),
                                        s.getCreatedAt()))
                .toList();
    }

    @Transactional
    public PracticeHintResponse getHint(UUID problemId, int level, ProgressActor actor) {
        PracticeProblemSpec spec = contentQueryService.getPracticeProblemById(problemId);
        if (level < 1 || level > spec.hints().size()) {
            throw new DomainException(
                    "Invalid hint level: " + level, HttpStatus.BAD_REQUEST, "INVALID_HINT_LEVEL");
        }
        ProblemStatusEntity status = findStatus(actor, problemId).orElse(null);
        List<Integer> unlocked = computeUnlockedHintLevels(spec.hints().size(), status);
        if (!unlocked.contains(level)) {
            int requiredFails = level == 2 ? 2 : 4;
            throw new DomainException(
                    "Hint " + level + " unlocks after " + requiredFails + " failed attempts",
                    HttpStatus.FORBIDDEN,
                    "HINT_LOCKED");
        }

        boolean alreadyRecorded =
                actor.isAuthenticated()
                        ? hintUnlockRepository
                                .findByUserIdAndProblemIdAndHintLevel(
                                        actor.userId(), problemId, level)
                                .isPresent()
                        : hintUnlockRepository
                                .findByAnonymousIdAndProblemIdAndHintLevel(
                                        actor.anonymousId(), problemId, level)
                                .isPresent();
        if (!alreadyRecorded) {
            hintUnlockRepository.save(
                    new HintUnlockEntity(
                            UuidV7Generator.next(),
                            actor.userId(),
                            actor.anonymousId(),
                            problemId,
                            level,
                            Instant.now()));
            recordEvent(
                    actor, "hint_unlocked", Map.of("problemSlug", spec.slug(), "hintLevel", level));
        }
        return new PracticeHintResponse(level, spec.hints().get(level - 1), true);
    }

    @Transactional(readOnly = true)
    public PracticeSolutionResponse getSolution(UUID problemId, ProgressActor actor) {
        PracticeProblemSpec spec = contentQueryService.getPracticeProblemById(problemId);
        ProblemStatusEntity status = findStatus(actor, problemId).orElse(null);
        if (!isSolutionUnlocked(status)) {
            throw new DomainException(
                    "Solution unlocks after solving or 5 failed attempts",
                    HttpStatus.FORBIDDEN,
                    "SOLUTION_LOCKED");
        }
        return new PracticeSolutionResponse(
                spec.problemId(), spec.slug(), spec.referenceSolution());
    }

    private void updateProblemStatus(
            ProgressActor actor,
            UUID problemId,
            boolean passed,
            String verificationLevel,
            Instant now) {
        ProblemStatusEntity st =
                findStatus(actor, problemId)
                        .orElseGet(
                                () ->
                                        new ProblemStatusEntity(
                                                UuidV7Generator.next(),
                                                actor.userId(),
                                                actor.anonymousId(),
                                                problemId,
                                                "UNSOLVED",
                                                0,
                                                0,
                                                null,
                                                null,
                                                now));
        st.setAttempts(st.getAttempts() + 1);
        st.setUpdatedAt(now);
        if (passed) {
            boolean alreadyServerSolved =
                    "SOLVED".equals(st.getStatus())
                            && SERVER_VERIFIED.equals(st.getVerificationLevel());
            if (!alreadyServerSolved) {
                if (SERVER_VERIFIED.equals(verificationLevel)) {
                    st.setStatus("SOLVED");
                    st.setVerificationLevel(SERVER_VERIFIED);
                } else {
                    st.setStatus("SELF_VERIFIED");
                    st.setVerificationLevel(SELF_VERIFIED);
                }
                if (st.getSolvedAt() == null) {
                    st.setSolvedAt(now);
                }
            }
        } else {
            st.setFailedAttempts(st.getFailedAttempts() + 1);
            if ("UNSOLVED".equals(st.getStatus())) {
                st.setStatus("ATTEMPTED");
            }
        }
        problemStatusRepository.save(st);
    }

    private static List<Integer> computeUnlockedHintLevels(
            int totalHints, ProblemStatusEntity status) {
        int fails = status != null ? status.getFailedAttempts() : 0;
        boolean solved =
                status != null
                        && ("SOLVED".equals(status.getStatus())
                                || "SELF_VERIFIED".equals(status.getStatus()));
        java.util.ArrayList<Integer> unlocked = new java.util.ArrayList<>();
        if (totalHints >= 1) {
            unlocked.add(1);
        }
        if (totalHints >= 2 && (solved || fails >= 2)) {
            unlocked.add(2);
        }
        if (totalHints >= 3 && (solved || fails >= 4)) {
            unlocked.add(3);
        }
        return unlocked;
    }

    private static boolean isSolutionUnlocked(ProblemStatusEntity status) {
        if (status == null) {
            return false;
        }
        if ("SOLVED".equals(status.getStatus()) || "SELF_VERIFIED".equals(status.getStatus())) {
            return true;
        }
        return status.getFailedAttempts() >= 5;
    }

    private Optional<ProblemStatusEntity> findStatus(ProgressActor actor, UUID problemId) {
        return actor.isAuthenticated()
                ? problemStatusRepository.findByUserIdAndProblemId(actor.userId(), problemId)
                : problemStatusRepository.findByAnonymousIdAndProblemId(
                        actor.anonymousId(), problemId);
    }

    private Map<UUID, ProblemStatusEntity> loadStatusMap(
            ProgressActor actor, List<UUID> problemIds) {
        if (problemIds.isEmpty()) {
            return Map.of();
        }
        List<ProblemStatusEntity> list =
                actor.isAuthenticated()
                        ? problemStatusRepository.findAllByUserIdAndProblemIdIn(
                                actor.userId(), problemIds)
                        : problemStatusRepository.findAllByAnonymousIdAndProblemIdIn(
                                actor.anonymousId(), problemIds);
        return list.stream().collect(Collectors.toMap(ProblemStatusEntity::getProblemId, s -> s));
    }

    private Optional<SubmissionEntity> findByIdempotency(
            ProgressActor actor, String idempotencyKey) {
        return actor.isAuthenticated()
                ? submissionRepository.findByUserIdAndIdempotencyKey(actor.userId(), idempotencyKey)
                : submissionRepository.findByAnonymousIdAndIdempotencyKey(
                        actor.anonymousId(), idempotencyKey);
    }

    private PracticeSubmissionResponse toResponse(
            SubmissionEntity sub,
            String errorDetail,
            PracticeSubmissionResponse.SampleFailureDto sampleFailure) {
        List<PracticeSubmissionResponse.TestVerdictDto> tests =
                testResultRepository.findAllBySubmissionIdOrderByTestIndexAsc(sub.getId()).stream()
                        .map(
                                r ->
                                        new PracticeSubmissionResponse.TestVerdictDto(
                                                r.getTestIndex(),
                                                r.isSample(),
                                                r.getVerdict(),
                                                r.getRuntimeMs() != null ? r.getRuntimeMs() : 0L))
                        .toList();
        return new PracticeSubmissionResponse(
                sub.getId(),
                sub.getProblemId(),
                sub.getLanguage(),
                sub.getVerdict(),
                sub.getVerificationLevel(),
                sub.isCountsForXp(),
                sub.getRuntimeMs(),
                sub.getPassedCount(),
                sub.getTotalCount(),
                errorDetail,
                sampleFailure,
                tests,
                sub.getCreatedAt());
    }

    private void recordEvent(
            ProgressActor actor, String eventName, Map<String, Object> properties) {
        UUID anonUuid = null;
        if (actor.anonymousId() != null && !actor.anonymousId().isBlank()) {
            try {
                anonUuid = UUID.fromString(actor.anonymousId());
            } catch (IllegalArgumentException ignored) {
                anonUuid =
                        UUID.nameUUIDFromBytes(
                                actor.anonymousId().getBytes(StandardCharsets.UTF_8));
            }
        }
        String propsJson = "{}";
        try {
            propsJson = objectMapper.writeValueAsString(properties);
        } catch (Exception ignored) {
            // keep empty JSON
        }
        analyticsEventService.recordEvent(actor.userId(), anonUuid, eventName, propsJson);
    }

    private static String normalizeIdemKey(String key) {
        return (key == null || key.isBlank()) ? null : key.trim();
    }
}
