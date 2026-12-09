package com.algolevel.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.exception.DomainException;
import com.algolevel.study.dto.StudyDtos.PreQuizResult;
import com.algolevel.study.dto.StudyDtos.StudyParticipantSummary;
import com.algolevel.study.dto.StudyDtos.StudyQuestionPublic;
import com.algolevel.study.dto.StudyDtos.StudyQuizResult;
import com.algolevel.study.entity.StudyInviteEntity;
import com.algolevel.study.entity.StudyParticipantEntity;
import com.algolevel.study.entity.StudySessionEntity;
import com.algolevel.study.repository.StudyInviteRepository;
import com.algolevel.study.repository.StudyParticipantRepository;
import com.algolevel.study.repository.StudyResponseRepository;
import com.algolevel.study.repository.StudySessionRepository;
import com.algolevel.study.service.StudyQuizBank;
import com.algolevel.study.service.StudyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class StudyServiceTest {

    @Test
    void inviteCodeIsSingleUseAndConsentRequiredBeforePreQuiz() {
        StudyInviteRepository inviteRepo = mock(StudyInviteRepository.class);
        StudyParticipantRepository participantRepo = mock(StudyParticipantRepository.class);
        StudySessionRepository sessionRepo = mock(StudySessionRepository.class);
        StudyResponseRepository responseRepo = mock(StudyResponseRepository.class);
        AnalyticsEventService analytics = mock(AnalyticsEventService.class);

        Instant t0 = Instant.parse("2026-12-09T00:00:00Z");
        StudyInviteEntity invite =
                new StudyInviteEntity(
                        UUID.randomUUID(),
                        "STUDY-AAAA-BBBB",
                        null,
                        null,
                        t0.plus(Duration.ofDays(7)),
                        t0);

        when(inviteRepo.findByCodeIgnoreCase("STUDY-AAAA-BBBB")).thenReturn(Optional.of(invite));
        when(inviteRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(participantRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StudyService service =
                new StudyService(
                        inviteRepo,
                        participantRepo,
                        sessionRepo,
                        responseRepo,
                        new StudyQuizBank(),
                        analytics,
                        new ObjectMapper(),
                        Clock.fixed(t0, ZoneOffset.UTC));

        StudyParticipantSummary summary = service.redeemInvite("STUDY-AAAA-BBBB");
        assertThat(summary.pseudonymousCode()).startsWith("P-");

        // Second redemption fails
        assertThatThrownBy(() -> service.redeemInvite("STUDY-AAAA-BBBB"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("already been used");

        // Pre-quiz blocked before consent
        when(participantRepo.findById(summary.participantId()))
                .thenReturn(
                        Optional.of(
                                new StudyParticipantEntity(
                                        summary.participantId(),
                                        summary.pseudonymousCode(),
                                        invite.getId(),
                                        "A",
                                        t0)));
        assertThatThrownBy(() -> service.getPreQuiz(summary.participantId()))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("consent");
    }

    @Test
    void stratifiedAssignmentBalancesGroupsAndPublicQuizNeverLeaksAnswers() throws Exception {
        StudyInviteRepository inviteRepo = mock(StudyInviteRepository.class);
        StudyParticipantRepository participantRepo = mock(StudyParticipantRepository.class);
        StudySessionRepository sessionRepo = mock(StudySessionRepository.class);
        StudyResponseRepository responseRepo = mock(StudyResponseRepository.class);
        AnalyticsEventService analytics = mock(AnalyticsEventService.class);

        Instant t0 = Instant.parse("2026-12-09T00:00:00Z");
        UUID pId = UUID.randomUUID();
        StudyParticipantEntity participant =
                new StudyParticipantEntity(pId, "P-111111", UUID.randomUUID(), "A", t0);
        participant.setConsentedAt(t0);

        // Two existing high-score Group A participants -> next high-score participant gets Group B
        StudyParticipantEntity existing1 =
                new StudyParticipantEntity(UUID.randomUUID(), "P-E1", UUID.randomUUID(), "A", t0);
        existing1.setPreQuizScore(100);
        StudyParticipantEntity existing2 =
                new StudyParticipantEntity(UUID.randomUUID(), "P-E2", UUID.randomUUID(), "A", t0);
        existing2.setPreQuizScore(75);

        when(participantRepo.findById(pId)).thenReturn(Optional.of(participant));
        when(participantRepo.findAllByPreQuizScoreIsNotNull())
                .thenReturn(List.of(existing1, existing2));
        when(participantRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StudyQuizBank bank = new StudyQuizBank();
        StudyService service =
                new StudyService(
                        inviteRepo,
                        participantRepo,
                        sessionRepo,
                        responseRepo,
                        bank,
                        analytics,
                        new ObjectMapper(),
                        Clock.fixed(t0, ZoneOffset.UTC));

        List<StudyQuestionPublic> preQuiz = service.getPreQuiz(pId);
        String rawJson = new ObjectMapper().writeValueAsString(preQuiz);
        assertThat(rawJson).doesNotContain("correctKey");

        PreQuizResult result =
                service.submitPreQuiz(
                        pId,
                        Map.of(
                                "pre-bs-1", "b",
                                "pre-bs-2", "b",
                                "pre-ms-1", "b",
                                "pre-ms-2", "c"));
        assertThat(result.score()).isEqualTo(100);
        assertThat(result.assignedGroup()).isEqualTo("B");
    }

    @Test
    void serverClockMeasuresTimeToPassAndIdleSessionIsMarkedAbandoned() {
        StudyInviteRepository inviteRepo = mock(StudyInviteRepository.class);
        StudyParticipantRepository participantRepo = mock(StudyParticipantRepository.class);
        StudySessionRepository sessionRepo = mock(StudySessionRepository.class);
        StudyResponseRepository responseRepo = mock(StudyResponseRepository.class);
        AnalyticsEventService analytics = mock(AnalyticsEventService.class);

        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-09T00:00:00Z"));
        Clock mutableClock =
                new Clock() {
                    @Override
                    public ZoneOffset getZone() {
                        return ZoneOffset.UTC;
                    }

                    @Override
                    public Clock withZone(java.time.ZoneId zone) {
                        return this;
                    }

                    @Override
                    public Instant instant() {
                        return now.get();
                    }
                };

        UUID pId = UUID.randomUUID();
        StudyParticipantEntity participant =
                new StudyParticipantEntity(pId, "P-TIMED", UUID.randomUUID(), "B", now.get());
        participant.setConsentedAt(now.get());
        participant.setPreQuizScore(50);
        participant.setPreQuizCompletedAt(now.get());

        StudySessionEntity session =
                new StudySessionEntity(
                        UUID.randomUUID(), pId, "binary-search", "IN_PROGRESS", now.get());

        when(participantRepo.findById(pId)).thenReturn(Optional.of(participant));
        when(sessionRepo.findByParticipantIdAndAlgorithmSlug(pId, "binary-search"))
                .thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        StudyService service =
                new StudyService(
                        inviteRepo,
                        participantRepo,
                        sessionRepo,
                        responseRepo,
                        new StudyQuizBank(),
                        analytics,
                        new ObjectMapper(),
                        mutableClock);

        // Advance server clock by 95 seconds -> pass
        now.set(now.get().plusSeconds(95));
        StudyQuizResult pass =
                service.submitStudyQuiz(
                        pId,
                        "binary-search",
                        Map.of(
                                "s-bs-1", "b",
                                "s-bs-2", "a",
                                "s-bs-3", "b",
                                "s-bs-4", "b",
                                "s-bs-5", "b"));
        assertThat(pass.passed()).isTrue();
        assertThat(pass.timeToPassSeconds()).isEqualTo(95L);
        assertThat(pass.status()).isEqualTo("PASSED");

        // Now test idle abandonment on merge-sort (> 60 mins)
        StudySessionEntity stale =
                new StudySessionEntity(
                        UUID.randomUUID(), pId, "merge-sort", "IN_PROGRESS", now.get());
        when(sessionRepo.findByParticipantIdAndAlgorithmSlug(pId, "merge-sort"))
                .thenReturn(Optional.of(stale));
        now.set(now.get().plus(Duration.ofMinutes(65)));
        assertThatThrownBy(() -> service.submitStudyQuiz(pId, "merge-sort", Map.of("s-ms-1", "a")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("abandoned");
        assertThat(stale.getStatus()).isEqualTo("ABANDONED");
    }
}
