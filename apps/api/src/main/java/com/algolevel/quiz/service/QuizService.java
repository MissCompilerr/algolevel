package com.algolevel.quiz.service;

import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.event.GuestMergedEvent;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.content.dto.AlgorithmQuizResponse;
import com.algolevel.content.dto.QuizGradingPayload;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.progress.service.ProgressService;
import com.algolevel.quiz.config.QuizScoringProperties;
import com.algolevel.quiz.dto.QuizAttemptStartResponse;
import com.algolevel.quiz.dto.QuizSubmitRequest;
import com.algolevel.quiz.dto.QuizSubmitResponse;
import com.algolevel.quiz.entity.MissedQuestionEntity;
import com.algolevel.quiz.entity.QuizAttemptAnswerEntity;
import com.algolevel.quiz.entity.QuizAttemptEntity;
import com.algolevel.quiz.repository.MissedQuestionRepository;
import com.algolevel.quiz.repository.QuizAttemptAnswerRepository;
import com.algolevel.quiz.repository.QuizAttemptRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuizService {

    private final QuizAttemptRepository attemptRepository;
    private final QuizAttemptAnswerRepository answerRepository;
    private final MissedQuestionRepository missedQuestionRepository;
    private final ContentQueryService contentQueryService;
    private final ProgressService progressService;
    private final AnalyticsEventService analyticsEventService;
    private final QuizScoringProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    public QuizService(
            QuizAttemptRepository attemptRepository,
            QuizAttemptAnswerRepository answerRepository,
            MissedQuestionRepository missedQuestionRepository,
            ContentQueryService contentQueryService,
            ProgressService progressService,
            AnalyticsEventService analyticsEventService,
            QuizScoringProperties properties,
            ObjectMapper objectMapper) {
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.missedQuestionRepository = missedQuestionRepository;
        this.contentQueryService = contentQueryService;
        this.progressService = progressService;
        this.analyticsEventService = analyticsEventService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public QuizAttemptStartResponse startAttempt(String algorithmSlug, ProgressActor actor) {
        enforceRateLimit(actor);
        QuizGradingPayload payload = contentQueryService.getQuizGradingPayload(algorithmSlug);
        Instant now = Instant.now();

        Optional<QuizAttemptEntity> existingActive =
                actor.isAuthenticated()
                        ? attemptRepository.findByUserIdAndAlgorithmIdAndStatus(
                                actor.userId(), payload.algorithmId(), "ACTIVE")
                        : attemptRepository.findByAnonymousIdAndAlgorithmIdAndStatus(
                                actor.anonymousId(), payload.algorithmId(), "ACTIVE");

        if (existingActive.isPresent()) {
            QuizAttemptEntity active = existingActive.get();
            if (active.getExpiresAt().isAfter(now)) {
                return toStartResponse(active, payload);
            }
            active.setStatus("EXPIRED");
            attemptRepository.save(active);
        }

        enforceCooldown(actor, payload.algorithmId(), now);

        List<QuizGradingPayload.QuizQuestionKey> shuffledQuestions =
                new ArrayList<>(payload.questions());
        Collections.shuffle(shuffledQuestions);

        List<UUID> questionOrder = new ArrayList<>();
        Map<String, List<String>> optionOrders = new HashMap<>();
        for (QuizGradingPayload.QuizQuestionKey q : shuffledQuestions) {
            questionOrder.add(q.questionId());
            List<String> optKeys =
                    q.options().stream()
                            .map(AlgorithmQuizResponse.QuizOptionDto::key)
                            .collect(Collectors.toCollection(ArrayList::new));
            Collections.shuffle(optKeys);
            optionOrders.put(q.questionId().toString(), optKeys);
        }

        Instant expiresAt = now.plus(Duration.ofMinutes(properties.getAttemptTtlMinutes()));
        QuizAttemptEntity attempt =
                new QuizAttemptEntity(
                        UuidV7Generator.next(),
                        actor.isAuthenticated() ? actor.userId() : null,
                        actor.isAuthenticated() ? null : actor.anonymousId(),
                        payload.algorithmId(),
                        payload.versionId(),
                        writeJson(questionOrder),
                        writeJson(optionOrders),
                        now,
                        expiresAt,
                        shuffledQuestions.size());
        attemptRepository.save(attempt);

        analyticsEventService.recordEvent(
                actor.userId(),
                parseUuidOrNull(actor.anonymousId()),
                "quiz_started",
                "{\"algorithmSlug\":\"" + algorithmSlug + "\"}");

        return toStartResponse(attempt, payload);
    }

    @Transactional
    public QuizSubmitResponse submitAttempt(
            UUID attemptId, QuizSubmitRequest request, ProgressActor actor) {
        QuizAttemptEntity attempt =
                attemptRepository
                        .findById(attemptId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Quiz attempt not found",
                                                HttpStatus.NOT_FOUND,
                                                "QUIZ_ATTEMPT_NOT_FOUND"));

        verifyOwnership(attempt, actor);

        QuizGradingPayload payload =
                contentQueryService.getQuizGradingPayloadByVersion(
                        attempt.getAlgorithmId(), attempt.getAlgorithmVersionId());

        if ("SUBMITTED".equals(attempt.getStatus())) {
            return buildAlreadySubmittedResponse(attempt, payload, actor);
        }

        Instant now = Instant.now();
        if ("EXPIRED".equals(attempt.getStatus()) || attempt.getExpiresAt().isBefore(now)) {
            attempt.setStatus("EXPIRED");
            attemptRepository.save(attempt);
            throw new DomainException(
                    "Quiz attempt has expired. Please start a new attempt.",
                    HttpStatus.GONE,
                    "QUIZ_ATTEMPT_EXPIRED");
        }

        Map<UUID, String> submittedByQ = new HashMap<>();
        for (QuizSubmitRequest.AnswerSubmission ans : request.answers()) {
            submittedByQ.put(ans.questionId(), ans.selectedOptionKey());
        }

        int total = Math.max(1, payload.questions().size());
        int correctCount = 0;
        List<QuizSubmitResponse.QuestionReview> reviews = new ArrayList<>();

        for (QuizGradingPayload.QuizQuestionKey q : payload.questions()) {
            String selected = submittedByQ.getOrDefault(q.questionId(), "");
            boolean isCorrect = q.correctOptionKey().equals(selected);
            if (isCorrect) {
                correctCount++;
            } else {
                recordMissedQuestion(actor, q.questionId(), attempt.getAlgorithmId());
            }

            answerRepository.save(
                    new QuizAttemptAnswerEntity(
                            UuidV7Generator.next(),
                            attempt.getId(),
                            q.questionId(),
                            selected,
                            isCorrect));

            reviews.add(
                    new QuizSubmitResponse.QuestionReview(
                            q.questionId(),
                            q.prompt(),
                            selected,
                            q.correctOptionKey(),
                            isCorrect,
                            q.explanation()));
        }

        int score = (int) Math.round((correctCount * 100.0) / total);
        boolean passed = score >= properties.getOneStarMinScore();

        attempt.setScore(score);
        attempt.setCorrectCount(correctCount);
        attempt.setSubmittedAt(now);
        attempt.setStatus("SUBMITTED");
        attempt.setIdempotencyKey(request.idempotencyKey());
        attemptRepository.save(attempt);

        ProgressService.QuizProgressUpdate progressUpdate =
                progressService.recordQuizOutcome(
                        attempt.getAlgorithmId(),
                        attempt.getAlgorithmVersionId(),
                        score,
                        passed,
                        properties.getOneStarMinScore(),
                        properties.getTwoStarMinScore(),
                        properties.getThreeStarMinScore(),
                        actor);

        long durationSec = Math.max(0, Duration.between(attempt.getStartedAt(), now).getSeconds());
        analyticsEventService.recordEvent(
                actor.userId(),
                parseUuidOrNull(actor.anonymousId()),
                "quiz_submitted",
                "{\"algorithmSlug\":\""
                        + payload.algorithmSlug()
                        + "\",\"score\":"
                        + score
                        + ",\"durationSeconds\":"
                        + durationSec
                        + "}");

        if (progressUpdate.totalStars() >= 1) {
            analyticsEventService.recordEvent(
                    actor.userId(),
                    parseUuidOrNull(actor.anonymousId()),
                    "level_completed",
                    "{\"algorithmSlug\":\""
                            + payload.algorithmSlug()
                            + "\",\"stars\":"
                            + progressUpdate.totalStars()
                            + "}");
        }

        return new QuizSubmitResponse(
                attempt.getId(),
                payload.algorithmSlug(),
                score,
                correctCount,
                payload.questions().size(),
                progressUpdate.starsEarned(),
                progressUpdate.totalStars(),
                passed,
                false,
                now,
                reviews,
                progressUpdate.unlockedLevelSlugs());
    }

    @EventListener
    @Transactional
    public void onGuestMerged(GuestMergedEvent event) {
        if (event.anonymousId() == null || event.userId() == null) {
            return;
        }
        String anonId = event.anonymousId().toString();
        for (QuizAttemptEntity guestAttempt : attemptRepository.findAllByAnonymousId(anonId)) {
            if ("ACTIVE".equals(guestAttempt.getStatus())) {
                Optional<QuizAttemptEntity> userActive =
                        attemptRepository.findByUserIdAndAlgorithmIdAndStatus(
                                event.userId(), guestAttempt.getAlgorithmId(), "ACTIVE");
                if (userActive.isPresent()) {
                    guestAttempt.setStatus("EXPIRED");
                }
            }
            guestAttempt.setUserId(event.userId());
            guestAttempt.setAnonymousId(null);
            attemptRepository.save(guestAttempt);
        }
    }

    private QuizSubmitResponse buildAlreadySubmittedResponse(
            QuizAttemptEntity attempt, QuizGradingPayload payload, ProgressActor actor) {
        Map<UUID, QuizAttemptAnswerEntity> savedByQ =
                answerRepository.findAllByAttemptId(attempt.getId()).stream()
                        .collect(Collectors.toMap(QuizAttemptAnswerEntity::getQuestionId, a -> a));
        List<QuizSubmitResponse.QuestionReview> reviews =
                payload.questions().stream()
                        .map(
                                q -> {
                                    QuizAttemptAnswerEntity saved = savedByQ.get(q.questionId());
                                    String sel = saved != null ? saved.getSelectedOptionKey() : "";
                                    boolean ok = saved != null && saved.isCorrect();
                                    return new QuizSubmitResponse.QuestionReview(
                                            q.questionId(),
                                            q.prompt(),
                                            sel,
                                            q.correctOptionKey(),
                                            ok,
                                            q.explanation());
                                })
                        .toList();

        int score = attempt.getScore() != null ? attempt.getScore() : 0;
        var roadmap = progressService.getAlgorithmRoadmap(payload.algorithmSlug(), actor);
        return new QuizSubmitResponse(
                attempt.getId(),
                payload.algorithmSlug(),
                score,
                attempt.getCorrectCount() != null ? attempt.getCorrectCount() : 0,
                attempt.getTotalQuestions(),
                roadmap.stars(),
                roadmap.stars(),
                score >= properties.getOneStarMinScore(),
                true,
                attempt.getSubmittedAt(),
                reviews,
                List.of());
    }

    private void recordMissedQuestion(ProgressActor actor, UUID questionId, UUID algorithmId) {
        Optional<MissedQuestionEntity> existing =
                actor.isAuthenticated()
                        ? missedQuestionRepository.findByUserIdAndQuestionId(
                                actor.userId(), questionId)
                        : missedQuestionRepository.findByAnonymousIdAndQuestionId(
                                actor.anonymousId(), questionId);
        if (existing.isPresent()) {
            MissedQuestionEntity entity = existing.get();
            entity.incrementMissCount();
            missedQuestionRepository.save(entity);
        } else {
            missedQuestionRepository.save(
                    new MissedQuestionEntity(
                            UuidV7Generator.next(),
                            actor.isAuthenticated() ? actor.userId() : null,
                            actor.isAuthenticated() ? null : actor.anonymousId(),
                            questionId,
                            algorithmId));
        }
    }

    private void verifyOwnership(QuizAttemptEntity attempt, ProgressActor actor) {
        boolean owned =
                actor.isAuthenticated()
                        ? actor.userId().equals(attempt.getUserId())
                        : actor.anonymousId() != null
                                && actor.anonymousId().equals(attempt.getAnonymousId());
        if (!owned) {
            throw new DomainException(
                    "You do not own this quiz attempt",
                    HttpStatus.FORBIDDEN,
                    "QUIZ_ATTEMPT_FORBIDDEN");
        }
    }

    private void enforceCooldown(ProgressActor actor, UUID algorithmId, Instant now) {
        if (properties.getRetryCooldownSeconds() <= 0) {
            return;
        }
        Optional<QuizAttemptEntity> lastOpt =
                actor.isAuthenticated()
                        ? attemptRepository.findTopByUserIdAndAlgorithmIdOrderByStartedAtDesc(
                                actor.userId(), algorithmId)
                        : attemptRepository.findTopByAnonymousIdAndAlgorithmIdOrderByStartedAtDesc(
                                actor.anonymousId(), algorithmId);

        if (lastOpt.isPresent() && lastOpt.get().getSubmittedAt() != null) {
            Instant earliestNext =
                    lastOpt.get()
                            .getSubmittedAt()
                            .plusSeconds(properties.getRetryCooldownSeconds());
            if (now.isBefore(earliestNext)) {
                throw new DomainException(
                        "Please wait a few seconds before retrying this quiz.",
                        HttpStatus.TOO_MANY_REQUESTS,
                        "QUIZ_RETRY_COOLDOWN");
            }
        }
    }

    private void enforceRateLimit(ProgressActor actor) {
        String key = actor.isAuthenticated() ? "u:" + actor.userId() : "a:" + actor.anonymousId();
        Instant cutoff = Instant.now().minusSeconds(60);
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= properties.getMaxAttemptsPerMinute()) {
                throw new DomainException(
                        "Too many quiz attempts started. Please wait a minute.",
                        HttpStatus.TOO_MANY_REQUESTS,
                        "QUIZ_RATE_LIMITED");
            }
            timestamps.addLast(Instant.now());
        }
    }

    private QuizAttemptStartResponse toStartResponse(
            QuizAttemptEntity attempt, QuizGradingPayload payload) {
        List<UUID> order = readJson(attempt.getQuestionOrder(), new TypeReference<>() {});
        Map<String, List<String>> optOrders =
                readJson(attempt.getOptionOrders(), new TypeReference<>() {});
        Map<UUID, QuizGradingPayload.QuizQuestionKey> byId =
                payload.questions().stream()
                        .collect(
                                Collectors.toMap(
                                        QuizGradingPayload.QuizQuestionKey::questionId, q -> q));

        List<QuizAttemptStartResponse.QuizAttemptQuestionDto> questions = new ArrayList<>();
        for (UUID qId : order) {
            QuizGradingPayload.QuizQuestionKey q = byId.get(qId);
            if (q == null) continue;
            Map<String, AlgorithmQuizResponse.QuizOptionDto> optMap =
                    q.options().stream()
                            .collect(
                                    Collectors.toMap(
                                            AlgorithmQuizResponse.QuizOptionDto::key, o -> o));
            List<String> keys = optOrders.getOrDefault(qId.toString(), List.of());
            List<QuizAttemptStartResponse.QuizAttemptOptionDto> opts =
                    keys.stream()
                            .map(optMap::get)
                            .filter(o -> o != null)
                            .map(
                                    o ->
                                            new QuizAttemptStartResponse.QuizAttemptOptionDto(
                                                    o.key(), o.text()))
                            .toList();
            questions.add(
                    new QuizAttemptStartResponse.QuizAttemptQuestionDto(
                            q.questionId(), q.prompt(), q.difficulty(), opts));
        }

        return new QuizAttemptStartResponse(
                attempt.getId(),
                payload.algorithmSlug(),
                attempt.getAlgorithmVersionId(),
                attempt.getStartedAt(),
                attempt.getExpiresAt(),
                questions.size(),
                questions);
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize quiz metadata", ex);
        }
    }

    private <T> T readJson(String raw, TypeReference<T> ref) {
        try {
            return objectMapper.readValue(raw, ref);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to deserialize quiz metadata", ex);
        }
    }

    private UUID parseUuidOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
