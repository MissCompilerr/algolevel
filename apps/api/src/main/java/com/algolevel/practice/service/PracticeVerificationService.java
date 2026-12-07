package com.algolevel.practice.service;

import com.algolevel.common.security.ProgressActor;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.practice.repository.ProblemStatusRepository;
import com.algolevel.progress.service.PracticeVerificationProvider;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PracticeVerificationService implements PracticeVerificationProvider {

    private static final String SERVER_VERIFIED = "SERVER_VERIFIED";

    private final ContentQueryService contentQueryService;
    private final ProblemStatusRepository problemStatusRepository;

    public PracticeVerificationService(
            ContentQueryService contentQueryService,
            ProblemStatusRepository problemStatusRepository) {
        this.contentQueryService = contentQueryService;
        this.problemStatusRepository = problemStatusRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasServerVerifiedSolve(UUID algorithmId, ProgressActor actor) {
        List<UUID> problemIds = contentQueryService.getPracticeProblemIdsForAlgorithm(algorithmId);
        if (problemIds.isEmpty()) {
            return false;
        }
        if (actor.isAuthenticated()) {
            return problemStatusRepository.existsByUserIdAndProblemIdInAndVerificationLevel(
                    actor.userId(), problemIds, SERVER_VERIFIED);
        }
        return problemStatusRepository.existsByAnonymousIdAndProblemIdInAndVerificationLevel(
                actor.anonymousId(), problemIds, SERVER_VERIFIED);
    }
}
