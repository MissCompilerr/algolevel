package com.algolevel.study.service;

import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.study.dto.StudyDtos.InviteSummary;
import com.algolevel.study.dto.StudyDtos.PreQuizResult;
import com.algolevel.study.dto.StudyDtos.StudyParticipantState;
import com.algolevel.study.dto.StudyDtos.StudyParticipantSummary;
import com.algolevel.study.dto.StudyDtos.StudyQuestionPublic;
import com.algolevel.study.dto.StudyDtos.StudyQuizResult;
import com.algolevel.study.dto.StudyDtos.StudySessionResponse;
import com.algolevel.study.entity.StudyInviteEntity;
import com.algolevel.study.entity.StudyParticipantEntity;
import com.algolevel.study.entity.StudyResponseEntity;
import com.algolevel.study.entity.StudySessionEntity;
import com.algolevel.study.repository.StudyInviteRepository;
import com.algolevel.study.repository.StudyParticipantRepository;
import com.algolevel.study.repository.StudyResponseRepository;
import com.algolevel.study.repository.StudySessionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudyService {

    public static final int PASS_SCORE_THRESHOLD = 70;
    public static final int MAX_ATTEMPTS = 3;
    public static final Duration SESSION_IDLE_TIMEOUT = Duration.ofMinutes(60);
    public static final Set<String> STUDY_ALGORITHMS = Set.of("binary-search", "merge-sort");

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudyInviteRepository inviteRepository;
    private final StudyParticipantRepository participantRepository;
    private final StudySessionRepository sessionRepository;
    private final StudyResponseRepository responseRepository;
    private final StudyQuizBank quizBank;
    private final AnalyticsEventService analyticsEventService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Autowired
    public StudyService(
            StudyInviteRepository inviteRepository,
            StudyParticipantRepository participantRepository,
            StudySessionRepository sessionRepository,
            StudyResponseRepository responseRepository,
            StudyQuizBank quizBank,
            AnalyticsEventService analyticsEventService,
            ObjectMapper objectMapper) {
        this(
                inviteRepository,
                participantRepository,
                sessionRepository,
                responseRepository,
                quizBank,
                analyticsEventService,
                objectMapper,
                Clock.systemUTC());
    }

    public StudyService(
            StudyInviteRepository inviteRepository,
            StudyParticipantRepository participantRepository,
            StudySessionRepository sessionRepository,
            StudyResponseRepository responseRepository,
            StudyQuizBank quizBank,
            AnalyticsEventService analyticsEventService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.inviteRepository = inviteRepository;
        this.participantRepository = participantRepository;
        this.sessionRepository = sessionRepository;
        this.responseRepository = responseRepository;
        this.quizBank = quizBank;
        this.analyticsEventService = analyticsEventService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public List<InviteSummary> generateInvites(
            int count, int expiresInDays, String intendedGroup, UUID adminUserId) {
        String normalizedGroup = null;
        if (intendedGroup != null && !intendedGroup.isBlank()) {
            normalizedGroup = intendedGroup.trim().toUpperCase(Locale.ROOT);
            if (!"A".equals(normalizedGroup) && !"B".equals(normalizedGroup)) {
                throw new DomainException(
                        "intendedGroup must be A or B",
                        HttpStatus.BAD_REQUEST,
                        "INVALID_STUDY_GROUP");
            }
        }
        Instant now = clock.instant();
        Instant expiresAt = now.plus(Duration.ofDays(expiresInDays));
        List<InviteSummary> created = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String code = "STUDY-" + randomToken(4) + "-" + randomToken(4);
            StudyInviteEntity entity =
                    inviteRepository.save(
                            new StudyInviteEntity(
                                    UuidV7Generator.next(),
                                    code,
                                    normalizedGroup,
                                    adminUserId,
                                    expiresAt,
                                    now));
            created.add(
                    new InviteSummary(
                            entity.getId(),
                            entity.getCode(),
                            entity.getIntendedGroup(),
                            entity.getExpiresAt(),
                            entity.getUsedAt()));
        }
        return created;
    }

    @Transactional
    public StudyParticipantSummary redeemInvite(String rawCode) {
        String code = rawCode != null ? rawCode.trim().toUpperCase(Locale.ROOT) : "";
        StudyInviteEntity invite =
                inviteRepository
                        .findByCodeIgnoreCase(code)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Invalid study invite code",
                                                HttpStatus.BAD_REQUEST,
                                                "INVALID_STUDY_INVITE"));
        Instant now = clock.instant();
        if (invite.getUsedAt() != null) {
            throw new DomainException(
                    "Study invite code has already been used",
                    HttpStatus.CONFLICT,
                    "STUDY_INVITE_ALREADY_USED");
        }
        if (invite.getExpiresAt().isBefore(now)) {
            throw new DomainException(
                    "Study invite code has expired",
                    HttpStatus.BAD_REQUEST,
                    "STUDY_INVITE_EXPIRED");
        }
        invite.setUsedAt(now);
        inviteRepository.save(invite);

        String initialGroup = invite.getIntendedGroup() != null ? invite.getIntendedGroup() : "A";
        StudyParticipantEntity participant =
                participantRepository.save(
                        new StudyParticipantEntity(
                                UuidV7Generator.next(),
                                "P-" + randomToken(6),
                                invite.getId(),
                                initialGroup,
                                now));
        return toParticipantSummary(participant);
    }

    @Transactional
    public StudyParticipantSummary recordConsent(UUID participantId, String consentVersion) {
        StudyParticipantEntity participant = loadParticipant(participantId);
        if (participant.getConsentedAt() == null) {
            participant.setConsentedAt(clock.instant());
        }
        participant.setConsentVersion(consentVersion.trim());
        participantRepository.save(participant);
        return toParticipantSummary(participant);
    }

    @Transactional(readOnly = true)
    public List<StudyQuestionPublic> getPreQuiz(UUID participantId) {
        StudyParticipantEntity participant = loadParticipant(participantId);
        if (participant.getConsentedAt() == null) {
            throw new DomainException(
                    "Study consent is required before taking the pre-quiz",
                    HttpStatus.FORBIDDEN,
                    "STUDY_CONSENT_REQUIRED");
        }
        return quizBank.getPreQuizPublic();
    }

    @Transactional
    public PreQuizResult submitPreQuiz(UUID participantId, Map<String, String> answers) {
        StudyParticipantEntity participant = loadParticipant(participantId);
        if (participant.getConsentedAt() == null) {
            throw new DomainException(
                    "Study consent is required before submitting the pre-quiz",
                    HttpStatus.FORBIDDEN,
                    "STUDY_CONSENT_REQUIRED");
        }
        if (participant.getPreQuizCompletedAt() != null && participant.getPreQuizScore() != null) {
            return new PreQuizResult(
                    participant.getPreQuizScore(),
                    quizBank.getPreQuizInternal().size(),
                    Math.round(
                            participant.getPreQuizScore()
                                    * quizBank.getPreQuizInternal().size()
                                    / 100.0f),
                    participant.getAssignedGroup());
        }

        List<StudyQuizBank.InternalQuestion> questions = quizBank.getPreQuizInternal();
        int correct = 0;
        for (StudyQuizBank.InternalQuestion q : questions) {
            String given = answers != null ? answers.get(q.id()) : null;
            if (q.correctKey().equalsIgnoreCase(given != null ? given.trim() : "")) {
                correct++;
            }
        }
        int score = Math.round((correct * 100.0f) / questions.size());

        // Stratified random assignment balanced within score stratum unless invite forced a group
        StudyInviteEntity invite =
                inviteRepository.findById(participant.getInviteId()).orElse(null);
        String assignedGroup;
        if (invite != null && invite.getIntendedGroup() != null) {
            assignedGroup = invite.getIntendedGroup();
        } else {
            boolean highStratum = score > 50;
            long countA = 0;
            long countB = 0;
            for (StudyParticipantEntity existing :
                    participantRepository.findAllByPreQuizScoreIsNotNull()) {
                boolean sameStratum = (existing.getPreQuizScore() > 50) == highStratum;
                if (sameStratum) {
                    if ("A".equals(existing.getAssignedGroup())) {
                        countA++;
                    } else {
                        countB++;
                    }
                }
            }
            if (countA < countB) {
                assignedGroup = "A";
            } else if (countB < countA) {
                assignedGroup = "B";
            } else {
                assignedGroup = RANDOM.nextBoolean() ? "A" : "B";
            }
        }

        participant.setPreQuizScore(score);
        participant.setPreQuizCompletedAt(clock.instant());
        participant.setAssignedGroup(assignedGroup);
        participantRepository.save(participant);

        return new PreQuizResult(score, questions.size(), correct, assignedGroup);
    }

    @Transactional(readOnly = true)
    public StudyParticipantState getParticipantState(UUID participantId) {
        StudyParticipantEntity participant = loadParticipant(participantId);
        List<StudySessionResponse> sessions =
                sessionRepository.findAllByParticipantId(participantId).stream()
                        .map(s -> toSessionResponse(s, participant.getAssignedGroup()))
                        .toList();
        return new StudyParticipantState(toParticipantSummary(participant), sessions);
    }

    @Transactional
    public StudySessionResponse startSession(UUID participantId, String algorithmSlug) {
        validateStudyAlgorithm(algorithmSlug);
        StudyParticipantEntity participant = loadParticipant(participantId);
        if (participant.getConsentedAt() == null || participant.getPreQuizCompletedAt() == null) {
            throw new DomainException(
                    "Consent and pre-quiz must be completed before starting a study session",
                    HttpStatus.FORBIDDEN,
                    "STUDY_PREREQUISITES_INCOMPLETE");
        }

        StudySessionEntity existing =
                sessionRepository
                        .findByParticipantIdAndAlgorithmSlug(participantId, algorithmSlug)
                        .orElse(null);
        if (existing != null) {
            return toSessionResponse(existing, participant.getAssignedGroup());
        }

        Instant now = clock.instant();
        StudySessionEntity created =
                sessionRepository.save(
                        new StudySessionEntity(
                                UuidV7Generator.next(),
                                participantId,
                                algorithmSlug,
                                "IN_PROGRESS",
                                now));
        emitStudyEvent(
                participantId,
                "study_started",
                Map.of(
                        "algorithm",
                        algorithmSlug,
                        "group",
                        participant.getAssignedGroup(),
                        "participantCode",
                        participant.getPseudonymousCode()));
        return toSessionResponse(created, participant.getAssignedGroup());
    }

    @Transactional
    public StudySessionResponse endLearning(UUID participantId, String algorithmSlug) {
        validateStudyAlgorithm(algorithmSlug);
        StudyParticipantEntity participant = loadParticipant(participantId);
        StudySessionEntity session = loadSession(participantId, algorithmSlug);
        if ("IN_PROGRESS".equals(session.getStatus())) {
            Instant now = clock.instant();
            session.setStatus("READY_FOR_QUIZ");
            session.setLearningEndedAt(now);
            session.setLastActiveAt(now);
            sessionRepository.save(session);
            emitStudyEvent(
                    participantId,
                    "study_learning_ended",
                    Map.of(
                            "algorithm",
                            algorithmSlug,
                            "group",
                            participant.getAssignedGroup(),
                            "participantCode",
                            participant.getPseudonymousCode()));
        }
        return toSessionResponse(session, participant.getAssignedGroup());
    }

    @Transactional(readOnly = true)
    public List<StudyQuestionPublic> getStudyQuiz(UUID participantId, String algorithmSlug) {
        validateStudyAlgorithm(algorithmSlug);
        loadParticipant(participantId);
        loadSession(participantId, algorithmSlug);
        return quizBank.getStudyQuizPublic(algorithmSlug);
    }

    @Transactional
    public StudyQuizResult submitStudyQuiz(
            UUID participantId, String algorithmSlug, Map<String, String> answers) {
        validateStudyAlgorithm(algorithmSlug);
        StudyParticipantEntity participant = loadParticipant(participantId);
        StudySessionEntity session = loadSession(participantId, algorithmSlug);

        Instant now = clock.instant();
        if (("IN_PROGRESS".equals(session.getStatus())
                        || "READY_FOR_QUIZ".equals(session.getStatus()))
                && session.getLastActiveAt().plus(SESSION_IDLE_TIMEOUT).isBefore(now)) {
            session.setStatus("ABANDONED");
            session.setEndedAt(now);
            sessionRepository.save(session);
            emitStudyEvent(
                    participantId,
                    "study_abandoned",
                    Map.of("algorithm", algorithmSlug, "group", participant.getAssignedGroup()));
            throw new DomainException(
                    "Study session timed out due to inactivity and was marked abandoned",
                    HttpStatus.CONFLICT,
                    "STUDY_SESSION_ABANDONED");
        }

        if ("PASSED".equals(session.getStatus())
                || "FAILED_MAX_ATTEMPTS".equals(session.getStatus())
                || "ABANDONED".equals(session.getStatus())) {
            throw new DomainException(
                    "Study session is already finalized with status " + session.getStatus(),
                    HttpStatus.CONFLICT,
                    "STUDY_SESSION_FINALIZED");
        }

        List<StudyQuizBank.InternalQuestion> questions =
                quizBank.getStudyQuizInternal(algorithmSlug);
        int correct = 0;
        for (StudyQuizBank.InternalQuestion q : questions) {
            String given = answers != null ? answers.get(q.id()) : null;
            if (q.correctKey().equalsIgnoreCase(given != null ? given.trim() : "")) {
                correct++;
            }
        }
        int score = Math.round((correct * 100.0f) / questions.size());
        int attempt = session.getAttemptsCount() + 1;
        session.setAttemptsCount(attempt);
        session.setLastActiveAt(now);
        if (session.getFirstAttemptScore() == null) {
            session.setFirstAttemptScore(score);
        }

        boolean passed = score >= PASS_SCORE_THRESHOLD;
        if (passed) {
            long seconds = Math.max(0L, Duration.between(session.getStartedAt(), now).getSeconds());
            session.setStatus("PASSED");
            session.setPassedAt(now);
            session.setEndedAt(now);
            session.setPassingScore(score);
            session.setTimeToPassSeconds(seconds);
            emitStudyEvent(
                    participantId,
                    "study_quiz_passed",
                    Map.of(
                            "algorithm",
                            algorithmSlug,
                            "group",
                            participant.getAssignedGroup(),
                            "attemptNumber",
                            attempt,
                            "timeToPassSeconds",
                            seconds));
        } else if (attempt >= MAX_ATTEMPTS) {
            session.setStatus("FAILED_MAX_ATTEMPTS");
            session.setEndedAt(now);
        }
        sessionRepository.save(session);

        return new StudyQuizResult(
                score,
                passed,
                attempt,
                MAX_ATTEMPTS,
                session.getStatus(),
                session.getTimeToPassSeconds());
    }

    @Transactional
    public void submitFeedback(
            UUID participantId, String algorithmSlug, int confidenceRating, String feedback) {
        validateStudyAlgorithm(algorithmSlug);
        loadParticipant(participantId);
        StudySessionEntity session = loadSession(participantId, algorithmSlug);
        if (responseRepository.existsBySessionId(session.getId())) {
            return;
        }
        String sanitizedFeedback = feedback != null && !feedback.isBlank() ? feedback.trim() : null;
        responseRepository.save(
                new StudyResponseEntity(
                        UuidV7Generator.next(),
                        session.getId(),
                        participantId,
                        confidenceRating,
                        sanitizedFeedback,
                        clock.instant()));
    }

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public int abandonIdleSessions() {
        Instant cutoff = clock.instant().minus(SESSION_IDLE_TIMEOUT);
        List<StudySessionEntity> stale =
                sessionRepository.findAllByStatusInAndLastActiveAtBefore(
                        List.of("IN_PROGRESS", "READY_FOR_QUIZ"), cutoff);
        Instant now = clock.instant();
        for (StudySessionEntity session : stale) {
            session.setStatus("ABANDONED");
            session.setEndedAt(now);
            sessionRepository.save(session);
            emitStudyEvent(
                    session.getParticipantId(),
                    "study_abandoned",
                    Map.of("algorithm", session.getAlgorithmSlug()));
        }
        return stale.size();
    }

    private StudyParticipantEntity loadParticipant(UUID participantId) {
        if (participantId == null) {
            throw new DomainException(
                    "Missing X-Study-Participant header",
                    HttpStatus.UNAUTHORIZED,
                    "STUDY_PARTICIPANT_REQUIRED");
        }
        return participantRepository
                .findById(participantId)
                .orElseThrow(
                        () ->
                                new DomainException(
                                        "Study participant not found",
                                        HttpStatus.NOT_FOUND,
                                        "STUDY_PARTICIPANT_NOT_FOUND"));
    }

    private StudySessionEntity loadSession(UUID participantId, String algorithmSlug) {
        return sessionRepository
                .findByParticipantIdAndAlgorithmSlug(participantId, algorithmSlug)
                .orElseThrow(
                        () ->
                                new DomainException(
                                        "Study session not started for " + algorithmSlug,
                                        HttpStatus.NOT_FOUND,
                                        "STUDY_SESSION_NOT_FOUND"));
    }

    private void validateStudyAlgorithm(String algorithmSlug) {
        if (!STUDY_ALGORITHMS.contains(algorithmSlug)) {
            throw new DomainException(
                    "Algorithm is not part of the study: " + algorithmSlug,
                    HttpStatus.BAD_REQUEST,
                    "INVALID_STUDY_ALGORITHM");
        }
    }

    private void emitStudyEvent(UUID participantId, String eventName, Map<String, Object> props) {
        try {
            String json = objectMapper.writeValueAsString(props);
            analyticsEventService.recordEvent(null, participantId, eventName, json);
        } catch (Exception ignored) {
            // Study telemetry is best-effort; never fail study flow
        }
    }

    private StudyParticipantSummary toParticipantSummary(StudyParticipantEntity p) {
        return new StudyParticipantSummary(
                p.getId(),
                p.getPseudonymousCode(),
                p.getAssignedGroup(),
                p.getConsentedAt(),
                p.getConsentVersion(),
                p.getPreQuizScore(),
                p.getPreQuizCompletedAt());
    }

    private StudySessionResponse toSessionResponse(StudySessionEntity s, String assignedGroup) {
        return new StudySessionResponse(
                s.getId(),
                s.getAlgorithmSlug(),
                s.getStatus(),
                s.getStartedAt(),
                s.getLearningEndedAt(),
                s.getPassedAt(),
                s.getAttemptsCount(),
                s.getFirstAttemptScore(),
                s.getPassingScore(),
                s.getTimeToPassSeconds(),
                assignedGroup);
    }

    private String randomToken(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
