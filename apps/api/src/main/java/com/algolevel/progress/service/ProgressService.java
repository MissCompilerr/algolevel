package com.algolevel.progress.service;

import com.algolevel.common.event.GuestMergedEvent;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.content.dto.LevelProgressMeta;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.progress.dto.ContinueResponse;
import com.algolevel.progress.dto.MapLevelDto;
import com.algolevel.progress.dto.RoadmapResponse;
import com.algolevel.progress.entity.UserLevelProgressEntity;
import com.algolevel.progress.repository.UserLevelProgressRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgressService {

    public record QuizProgressUpdate(
            int starsEarned, int totalStars, List<String> unlockedLevelSlugs) {}

    private final UserLevelProgressRepository progressRepository;
    private final ContentQueryService contentQueryService;
    private final PracticeVerificationProvider practiceVerificationProvider;

    public ProgressService(
            UserLevelProgressRepository progressRepository,
            ContentQueryService contentQueryService) {
        this(progressRepository, contentQueryService, null);
    }

    @Autowired
    public ProgressService(
            UserLevelProgressRepository progressRepository,
            ContentQueryService contentQueryService,
            ObjectProvider<PracticeVerificationProvider> practiceVerificationProvider) {
        this.progressRepository = progressRepository;
        this.contentQueryService = contentQueryService;
        this.practiceVerificationProvider =
                practiceVerificationProvider != null
                        ? practiceVerificationProvider.getIfAvailable()
                        : null;
    }

    @Transactional(readOnly = true)
    public List<MapLevelDto> getMap(String worldSlug, ProgressActor actor) {
        List<LevelProgressMeta> worldLevels = contentQueryService.listWorldLevelMeta(worldSlug);
        Map<UUID, UserLevelProgressEntity> progressByLevel = loadProgressMap(actor);

        List<MapLevelDto> result = new ArrayList<>();
        for (LevelProgressMeta meta : worldLevels) {
            UserLevelProgressEntity prog = progressByLevel.get(meta.levelId());
            boolean unlocked = isLevelUnlocked(meta, progressByLevel);
            String status = resolveStatus(prog, unlocked);
            int stars = prog != null ? prog.getStars() : 0;
            int bestScore = prog != null ? prog.getBestScore() : 0;
            boolean contentUpdated =
                    prog != null
                            && prog.getAlgorithmVersionId() != null
                            && meta.publishedVersionId() != null
                            && !prog.getAlgorithmVersionId().equals(meta.publishedVersionId());

            result.add(
                    new MapLevelDto(
                            meta.levelSlug(),
                            meta.title(),
                            meta.algorithmSlug(),
                            meta.category(),
                            meta.difficulty(),
                            meta.sortOrder(),
                            meta.prerequisiteSlugs(),
                            status,
                            stars,
                            bestScore,
                            computeNextStage(prog),
                            false,
                            contentUpdated));
        }

        appendComingSoonPlaceholders(worldSlug, result);
        return result;
    }

    @Transactional(readOnly = true)
    public RoadmapResponse getAlgorithmRoadmap(String algorithmSlug, ProgressActor actor) {
        LevelProgressMeta meta = contentQueryService.getLevelMetaByAlgorithmSlug(algorithmSlug);
        Map<UUID, UserLevelProgressEntity> progressByLevel = loadProgressMap(actor);
        UserLevelProgressEntity prog = progressByLevel.get(meta.levelId());
        boolean unlocked = isLevelUnlocked(meta, progressByLevel);

        RoadmapResponse.StageFlags flags =
                prog == null
                        ? new RoadmapResponse.StageFlags(false, false, false, false, false)
                        : new RoadmapResponse.StageFlags(
                                prog.isConceptDone(),
                                prog.isVisualizeDone(),
                                prog.isCodeDone(),
                                prog.isPracticeDone(),
                                prog.isQuizDone());

        boolean contentUpdated =
                prog != null
                        && prog.getAlgorithmVersionId() != null
                        && meta.publishedVersionId() != null
                        && !prog.getAlgorithmVersionId().equals(meta.publishedVersionId());

        return new RoadmapResponse(
                meta.algorithmSlug(),
                meta.title(),
                meta.worldSlug(),
                meta.publishedVersionId(),
                prog != null ? prog.getAlgorithmVersionId() : null,
                contentUpdated,
                resolveStatus(prog, unlocked),
                prog != null ? prog.getStars() : 0,
                prog != null ? prog.getBestScore() : 0,
                flags,
                computeNextStage(prog));
    }

    @Transactional
    public RoadmapResponse completeStage(String algorithmSlug, String stage, ProgressActor actor) {
        LevelProgressMeta meta = contentQueryService.getLevelMetaByAlgorithmSlug(algorithmSlug);
        Map<UUID, UserLevelProgressEntity> progressByLevel = loadProgressMap(actor);

        if (!isLevelUnlocked(meta, progressByLevel)) {
            throw new DomainException(
                    "Complete prerequisite levels first to unlock " + meta.title(),
                    HttpStatus.FORBIDDEN,
                    "LEVEL_LOCKED");
        }

        UserLevelProgressEntity prog =
                findOrCreateProgress(actor, meta.levelId(), meta.publishedVersionId());
        String normalized = stage == null ? "" : stage.trim().toLowerCase();
        switch (normalized) {
            case "concept" -> prog.setConceptDone(true);
            case "visualize" -> prog.setVisualizeDone(true);
            case "code" -> prog.setCodeDone(true);
            case "practice" -> prog.setPracticeDone(true);
            default ->
                    throw new DomainException(
                            "Invalid stage: " + stage,
                            HttpStatus.BAD_REQUEST,
                            "INVALID_ROADMAP_STAGE");
        }

        if ("LOCKED".equals(prog.getStatus()) || "UNLOCKED".equals(prog.getStatus())) {
            prog.setStatus("IN_PROGRESS");
        }
        if (prog.getAlgorithmVersionId() == null) {
            prog.setAlgorithmVersionId(meta.publishedVersionId());
        }
        prog.setUpdatedAt(Instant.now());
        progressRepository.save(prog);

        return getAlgorithmRoadmap(algorithmSlug, actor);
    }

    @Transactional
    public QuizProgressUpdate recordQuizOutcome(
            UUID algorithmId,
            UUID versionId,
            int score,
            boolean passed,
            int oneStarMin,
            int twoStarMin,
            int threeStarMin,
            ProgressActor actor) {
        LevelProgressMeta meta =
                contentQueryService.listAllLevelMeta().stream()
                        .filter(m -> m.algorithmId().equals(algorithmId))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Level not found for algorithm",
                                                HttpStatus.NOT_FOUND,
                                                "LEVEL_NOT_FOUND"));

        Map<UUID, UserLevelProgressEntity> beforeMap = loadProgressMap(actor);
        UserLevelProgressEntity prog = findOrCreateProgress(actor, meta.levelId(), versionId);

        boolean hasServerVerifiedPractice =
                prog.isPracticeDone()
                        && (practiceVerificationProvider == null
                                || practiceVerificationProvider.hasServerVerifiedSolve(
                                        algorithmId, actor));

        int earnedStars = 0;
        if (score >= threeStarMin && hasServerVerifiedPractice) {
            earnedStars = 3;
        } else if (score >= twoStarMin) {
            earnedStars = 2;
        } else if (score >= oneStarMin) {
            earnedStars = 1;
        }

        int prevStars = prog.getStars();
        int newStars = Math.max(prevStars, earnedStars);
        prog.setStars(newStars);
        prog.setBestScore(Math.max(prog.getBestScore(), score));
        if (passed) {
            prog.setQuizDone(true);
        }
        if (newStars >= 1) {
            prog.setStatus("COMPLETED");
            if (prog.getCompletedAt() == null) {
                prog.setCompletedAt(Instant.now());
            }
        } else if ("UNLOCKED".equals(prog.getStatus()) || "LOCKED".equals(prog.getStatus())) {
            prog.setStatus("IN_PROGRESS");
        }
        if (newStars > prevStars || prog.getAlgorithmVersionId() == null) {
            prog.setAlgorithmVersionId(versionId);
        }
        prog.setUpdatedAt(Instant.now());
        progressRepository.save(prog);

        List<String> newlyUnlocked = recomputeDownstreamUnlocks(actor, beforeMap);
        return new QuizProgressUpdate(earnedStars, newStars, newlyUnlocked);
    }

    @Transactional(readOnly = true)
    public ContinueResponse getContinue(ProgressActor actor) {
        List<LevelProgressMeta> allLevels =
                contentQueryService.listAllLevelMeta().stream()
                        .sorted(Comparator.comparingInt(LevelProgressMeta::sortOrder))
                        .toList();
        Map<UUID, UserLevelProgressEntity> progressByLevel = loadProgressMap(actor);

        Optional<LevelProgressMeta> inProgress =
                allLevels.stream()
                        .filter(
                                m -> {
                                    UserLevelProgressEntity p = progressByLevel.get(m.levelId());
                                    return p != null && "IN_PROGRESS".equals(p.getStatus());
                                })
                        .findFirst();

        LevelProgressMeta target =
                inProgress.orElseGet(
                        () ->
                                allLevels.stream()
                                        .filter(
                                                m -> {
                                                    UserLevelProgressEntity p =
                                                            progressByLevel.get(m.levelId());
                                                    return (p == null || p.getStars() == 0)
                                                            && isLevelUnlocked(m, progressByLevel);
                                                })
                                        .findFirst()
                                        .orElse(allLevels.isEmpty() ? null : allLevels.get(0)));

        if (target == null) {
            return new ContinueResponse(false, null, null, null, null, 0, "LOCKED");
        }

        UserLevelProgressEntity prog = progressByLevel.get(target.levelId());
        boolean unlocked = isLevelUnlocked(target, progressByLevel);
        return new ContinueResponse(
                prog != null,
                target.algorithmSlug(),
                target.title(),
                target.worldSlug(),
                computeNextStage(prog),
                prog != null ? prog.getStars() : 0,
                resolveStatus(prog, unlocked));
    }

    @EventListener
    @Transactional
    public void onGuestMerged(GuestMergedEvent event) {
        if (event.anonymousId() == null || event.userId() == null) {
            return;
        }
        mergeGuestProgress(event.anonymousId().toString(), event.userId());
    }

    @Transactional
    public int mergeGuestProgress(String anonymousId, UUID userId) {
        if (anonymousId == null || anonymousId.isBlank() || userId == null) {
            return 0;
        }
        List<UserLevelProgressEntity> guestRows =
                progressRepository.findAllByAnonymousId(anonymousId);
        int merged = 0;

        for (UserLevelProgressEntity guest : guestRows) {
            Optional<UserLevelProgressEntity> existingOpt =
                    progressRepository.findByUserIdAndLevelId(userId, guest.getLevelId());
            if (existingOpt.isEmpty()) {
                guest.setUserId(userId);
                guest.setAnonymousId(null);
                guest.setUpdatedAt(Instant.now());
                progressRepository.save(guest);
            } else {
                UserLevelProgressEntity existing = existingOpt.get();
                if (guest.getStars() > existing.getStars()
                        && guest.getAlgorithmVersionId() != null) {
                    existing.setAlgorithmVersionId(guest.getAlgorithmVersionId());
                }
                existing.setStars(Math.max(existing.getStars(), guest.getStars()));
                existing.setBestScore(Math.max(existing.getBestScore(), guest.getBestScore()));
                existing.setConceptDone(existing.isConceptDone() || guest.isConceptDone());
                existing.setVisualizeDone(existing.isVisualizeDone() || guest.isVisualizeDone());
                existing.setCodeDone(existing.isCodeDone() || guest.isCodeDone());
                existing.setPracticeDone(existing.isPracticeDone() || guest.isPracticeDone());
                existing.setQuizDone(existing.isQuizDone() || guest.isQuizDone());
                if ("COMPLETED".equals(existing.getStatus())
                        || "COMPLETED".equals(guest.getStatus())) {
                    existing.setStatus("COMPLETED");
                } else if ("IN_PROGRESS".equals(existing.getStatus())
                        || "IN_PROGRESS".equals(guest.getStatus())) {
                    existing.setStatus("IN_PROGRESS");
                } else if ("UNLOCKED".equals(existing.getStatus())
                        || "UNLOCKED".equals(guest.getStatus())) {
                    existing.setStatus("UNLOCKED");
                }
                if (guest.getCompletedAt() != null
                        && (existing.getCompletedAt() == null
                                || guest.getCompletedAt().isBefore(existing.getCompletedAt()))) {
                    existing.setCompletedAt(guest.getCompletedAt());
                }
                existing.setUpdatedAt(Instant.now());
                progressRepository.save(existing);
                progressRepository.delete(guest);
            }
            merged++;
        }
        return merged;
    }

    private List<String> recomputeDownstreamUnlocks(
            ProgressActor actor, Map<UUID, UserLevelProgressEntity> beforeMap) {
        Map<UUID, UserLevelProgressEntity> afterMap = loadProgressMap(actor);
        List<String> newlyUnlocked = new ArrayList<>();

        for (LevelProgressMeta meta : contentQueryService.listAllLevelMeta()) {
            boolean wasUnlocked = isLevelUnlocked(meta, beforeMap);
            boolean isNowUnlocked = isLevelUnlocked(meta, afterMap);
            if (!wasUnlocked && isNowUnlocked) {
                UserLevelProgressEntity prog = afterMap.get(meta.levelId());
                if (prog == null) {
                    prog = findOrCreateProgress(actor, meta.levelId(), meta.publishedVersionId());
                }
                if ("LOCKED".equals(prog.getStatus())) {
                    prog.setStatus("UNLOCKED");
                    prog.setUpdatedAt(Instant.now());
                    progressRepository.save(prog);
                }
                newlyUnlocked.add(meta.levelSlug());
            }
        }
        return newlyUnlocked;
    }

    private Map<UUID, UserLevelProgressEntity> loadProgressMap(ProgressActor actor) {
        if (actor == null || !actor.isPresent()) {
            return Map.of();
        }
        List<UserLevelProgressEntity> rows =
                actor.isAuthenticated()
                        ? progressRepository.findAllByUserId(actor.userId())
                        : progressRepository.findAllByAnonymousId(actor.anonymousId());
        Map<UUID, UserLevelProgressEntity> map = new HashMap<>();
        for (UserLevelProgressEntity row : rows) {
            map.put(row.getLevelId(), row);
        }
        return map;
    }

    private UserLevelProgressEntity findOrCreateProgress(
            ProgressActor actor, UUID levelId, UUID versionId) {
        Optional<UserLevelProgressEntity> existing =
                actor.isAuthenticated()
                        ? progressRepository.findByUserIdAndLevelId(actor.userId(), levelId)
                        : progressRepository.findByAnonymousIdAndLevelId(
                                actor.anonymousId(), levelId);
        return existing.orElseGet(
                () ->
                        new UserLevelProgressEntity(
                                UuidV7Generator.next(),
                                actor.isAuthenticated() ? actor.userId() : null,
                                actor.isAuthenticated() ? null : actor.anonymousId(),
                                levelId,
                                versionId,
                                "UNLOCKED"));
    }

    private boolean isLevelUnlocked(
            LevelProgressMeta meta, Map<UUID, UserLevelProgressEntity> progressByLevel) {
        if (meta.prerequisiteLevelIds().isEmpty()) {
            return true;
        }
        for (UUID prereqId : meta.prerequisiteLevelIds()) {
            UserLevelProgressEntity prereqProg = progressByLevel.get(prereqId);
            if (prereqProg == null || prereqProg.getStars() < 1) {
                return false;
            }
        }
        return true;
    }

    private String resolveStatus(UserLevelProgressEntity prog, boolean unlocked) {
        if (prog != null) {
            if ("LOCKED".equals(prog.getStatus()) && unlocked) {
                return "UNLOCKED";
            }
            return prog.getStatus();
        }
        return unlocked ? "UNLOCKED" : "LOCKED";
    }

    private String computeNextStage(UserLevelProgressEntity prog) {
        if (prog == null || !prog.isConceptDone()) return "concept";
        if (!prog.isVisualizeDone()) return "visualize";
        if (!prog.isCodeDone()) return "code";
        if (!prog.isPracticeDone()) return "practice";
        if (!prog.isQuizDone()) return "quiz";
        return "completed";
    }

    private void appendComingSoonPlaceholders(String worldSlug, List<MapLevelDto> result) {
        int nextOrder = result.size() + 1;
        if ("dsa".equalsIgnoreCase(worldSlug)) {
            result.add(
                    new MapLevelDto(
                            "dijkstra-coming-soon",
                            "Dijkstra's Shortest Path",
                            "dijkstra",
                            "Graphs",
                            "intermediate",
                            nextOrder++,
                            List.of("bfs"),
                            "LOCKED",
                            0,
                            0,
                            "concept",
                            true,
                            false));
            result.add(
                    new MapLevelDto(
                            "dynamic-programming-coming-soon",
                            "Dynamic Programming Intro",
                            "dp-intro",
                            "Dynamic Programming",
                            "intermediate",
                            nextOrder,
                            List.of("dijkstra-coming-soon"),
                            "LOCKED",
                            0,
                            0,
                            "concept",
                            true,
                            false));
        } else if ("daa".equalsIgnoreCase(worldSlug)) {
            result.add(
                    new MapLevelDto(
                            "quick-sort-coming-soon",
                            "Quick Sort",
                            "quick-sort",
                            "Divide and Conquer",
                            "intermediate",
                            nextOrder++,
                            List.of("merge-sort"),
                            "LOCKED",
                            0,
                            0,
                            "concept",
                            true,
                            false));
            result.add(
                    new MapLevelDto(
                            "knapsack-coming-soon",
                            "0/1 Knapsack",
                            "knapsack",
                            "Dynamic Programming",
                            "advanced",
                            nextOrder,
                            List.of("quick-sort-coming-soon"),
                            "LOCKED",
                            0,
                            0,
                            "concept",
                            true,
                            false));
        }
    }
}
