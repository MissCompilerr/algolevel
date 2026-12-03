package com.algolevel.content.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.content.dto.AlgorithmDetailResponse;
import com.algolevel.content.dto.AlgorithmPracticeResponse;
import com.algolevel.content.dto.AlgorithmQuizResponse;
import com.algolevel.content.dto.ContentVersionSummary;
import com.algolevel.content.dto.LevelSummary;
import com.algolevel.content.dto.WorldSummary;
import com.algolevel.content.entity.AlgorithmEntity;
import com.algolevel.content.entity.AlgorithmVersionEntity;
import com.algolevel.content.entity.LevelEntity;
import com.algolevel.content.entity.PracticeProblemEntity;
import com.algolevel.content.entity.ProblemHintEntity;
import com.algolevel.content.entity.QuizQuestionEntity;
import com.algolevel.content.entity.WorldEntity;
import com.algolevel.content.repository.AlgorithmRepository;
import com.algolevel.content.repository.AlgorithmVersionRepository;
import com.algolevel.content.repository.LevelPrerequisiteRepository;
import com.algolevel.content.repository.LevelRepository;
import com.algolevel.content.repository.PracticeProblemRepository;
import com.algolevel.content.repository.ProblemHintRepository;
import com.algolevel.content.repository.ProblemTestCaseRepository;
import com.algolevel.content.repository.QuizQuestionRepository;
import com.algolevel.content.repository.WorldRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentQueryService {

    private final WorldRepository worldRepository;
    private final AlgorithmRepository algorithmRepository;
    private final AlgorithmVersionRepository versionRepository;
    private final LevelRepository levelRepository;
    private final LevelPrerequisiteRepository prerequisiteRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final PracticeProblemRepository practiceProblemRepository;
    private final ProblemTestCaseRepository testCaseRepository;
    private final ProblemHintRepository hintRepository;
    private final ObjectMapper objectMapper;

    public ContentQueryService(
            WorldRepository worldRepository,
            AlgorithmRepository algorithmRepository,
            AlgorithmVersionRepository versionRepository,
            LevelRepository levelRepository,
            LevelPrerequisiteRepository prerequisiteRepository,
            QuizQuestionRepository quizQuestionRepository,
            PracticeProblemRepository practiceProblemRepository,
            ProblemTestCaseRepository testCaseRepository,
            ProblemHintRepository hintRepository,
            ObjectMapper objectMapper) {
        this.worldRepository = worldRepository;
        this.algorithmRepository = algorithmRepository;
        this.versionRepository = versionRepository;
        this.levelRepository = levelRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.quizQuestionRepository = quizQuestionRepository;
        this.practiceProblemRepository = practiceProblemRepository;
        this.testCaseRepository = testCaseRepository;
        this.hintRepository = hintRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<WorldSummary> listWorlds() {
        return worldRepository.findAllByPublishedTrueOrderBySortOrderAsc().stream()
                .map(
                        w ->
                                new WorldSummary(
                                        w.getId(),
                                        w.getSlug(),
                                        w.getTitle(),
                                        w.getDescription(),
                                        w.getSortOrder()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LevelSummary> listWorldLevels(String worldSlug) {
        WorldEntity world =
                worldRepository
                        .findBySlugAndPublishedTrue(worldSlug)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "World not found: " + worldSlug,
                                                HttpStatus.NOT_FOUND,
                                                "WORLD_NOT_FOUND"));

        List<LevelEntity> levels =
                levelRepository.findAllByWorldIdOrderBySortOrderAsc(world.getId());
        if (levels.isEmpty()) {
            return List.of();
        }

        List<UUID> levelIds = levels.stream().map(LevelEntity::getId).toList();
        Map<UUID, String> levelSlugById =
                levels.stream().collect(Collectors.toMap(LevelEntity::getId, LevelEntity::getSlug));
        Map<UUID, List<String>> prereqsByLevelId =
                prerequisiteRepository.findAllByIdLevelIdIn(levelIds).stream()
                        .collect(
                                Collectors.groupingBy(
                                        p -> p.getId().getLevelId(),
                                        Collectors.mapping(
                                                p ->
                                                        levelSlugById.getOrDefault(
                                                                p.getId().getPrerequisiteLevelId(),
                                                                ""),
                                                Collectors.filtering(
                                                        s -> !s.isBlank(), Collectors.toList()))));

        Map<UUID, AlgorithmEntity> algosById =
                algorithmRepository
                        .findAllById(levels.stream().map(LevelEntity::getAlgorithmId).toList())
                        .stream()
                        .collect(Collectors.toMap(AlgorithmEntity::getId, a -> a));

        return levels.stream()
                .map(
                        l -> {
                            AlgorithmEntity algo = algosById.get(l.getAlgorithmId());
                            return new LevelSummary(
                                    l.getId(),
                                    l.getSlug(),
                                    l.getTitle(),
                                    algo != null ? algo.getSlug() : l.getSlug(),
                                    algo != null ? algo.getCategory() : "",
                                    algo != null ? algo.getDifficulty() : "",
                                    l.getSortOrder(),
                                    prereqsByLevelId.getOrDefault(l.getId(), List.of()));
                        })
                .toList();
    }

    @Transactional(readOnly = true)
    public AlgorithmDetailResponse getPublishedAlgorithm(String slug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(slug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
        WorldEntity world =
                worldRepository
                        .findById(algo.getWorldId())
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "World not found",
                                                HttpStatus.NOT_FOUND,
                                                "WORLD_NOT_FOUND"));
        JsonNode body = parseJson(version.getBody());
        return new AlgorithmDetailResponse(
                algo.getId(),
                version.getId(),
                version.getVersionNumber(),
                algo.getSlug(),
                version.getTitle(),
                world.getSlug(),
                algo.getCategory(),
                algo.getDifficulty(),
                version.getContentHash(),
                version.getReviewedBy(),
                body.get("identity"),
                body.get("concept"),
                body.get("visualization"),
                body.get("code"),
                body.get("learn_in_languages"));
    }

    @Transactional(readOnly = true)
    public AlgorithmQuizResponse getAlgorithmQuiz(String slug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(slug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);

        List<AlgorithmQuizResponse.QuizQuestionPublicDto> questions =
                quizQuestionRepository
                        .findAllByAlgorithmVersionIdOrderBySortOrderAsc(version.getId())
                        .stream()
                        .map(this::toPublicQuizQuestion)
                        .toList();

        return new AlgorithmQuizResponse(
                algo.getSlug(), version.getId(), version.getVersionNumber(), questions);
    }

    @Transactional(readOnly = true)
    public AlgorithmPracticeResponse getAlgorithmPractice(String slug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(slug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);

        List<PracticeProblemEntity> problems =
                practiceProblemRepository.findAllByAlgorithmVersionIdOrderBySortOrderAsc(
                        version.getId());

        List<AlgorithmPracticeResponse.PracticeProblemPublicDto> dtos =
                problems.stream()
                        .map(
                                p -> {
                                    List<String> hints =
                                            hintRepository
                                                    .findAllByPracticeProblemIdOrderBySortOrderAsc(
                                                            p.getId())
                                                    .stream()
                                                    .map(ProblemHintEntity::getHintText)
                                                    .toList();
                                    List<AlgorithmPracticeResponse.SampleTestCaseDto> samples =
                                            testCaseRepository
                                                    .findAllByPracticeProblemIdAndHiddenFalseOrderBySortOrderAsc(
                                                            p.getId())
                                                    .stream()
                                                    .map(
                                                            tc ->
                                                                    new AlgorithmPracticeResponse
                                                                            .SampleTestCaseDto(
                                                                            tc.getId(),
                                                                            tc.getLabel(),
                                                                            parseJson(
                                                                                    tc
                                                                                            .getInputPayload()),
                                                                            parseJson(
                                                                                    tc
                                                                                            .getExpectedOutput())))
                                                    .toList();
                                    return new AlgorithmPracticeResponse.PracticeProblemPublicDto(
                                            p.getId(),
                                            p.getSlug(),
                                            p.getTitle(),
                                            p.getDifficulty(),
                                            p.getPromptMd(),
                                            parseJson(p.getStarterCode()),
                                            hints,
                                            samples);
                                })
                        .toList();

        return new AlgorithmPracticeResponse(
                algo.getSlug(), version.getId(), version.getVersionNumber(), dtos);
    }

    @Transactional(readOnly = true)
    public List<ContentVersionSummary> listAllVersions() {
        Map<UUID, String> slugByAlgoId =
                algorithmRepository.findAll().stream()
                        .collect(
                                Collectors.toMap(AlgorithmEntity::getId, AlgorithmEntity::getSlug));
        return versionRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(
                        v ->
                                new ContentVersionSummary(
                                        v.getId(),
                                        v.getAlgorithmId(),
                                        slugByAlgoId.getOrDefault(v.getAlgorithmId(), ""),
                                        v.getVersionNumber(),
                                        v.getTitle(),
                                        v.getContentHash(),
                                        v.getStatus(),
                                        v.getReviewedBy(),
                                        v.getCreatedAt(),
                                        v.getPublishedAt()))
                .toList();
    }

    private AlgorithmQuizResponse.QuizQuestionPublicDto toPublicQuizQuestion(
            QuizQuestionEntity entity) {
        try {
            List<AlgorithmQuizResponse.QuizOptionDto> options =
                    objectMapper.readValue(entity.getOptions(), new TypeReference<>() {});
            return new AlgorithmQuizResponse.QuizQuestionPublicDto(
                    entity.getId(),
                    entity.getQuestionKey(),
                    entity.getPrompt(),
                    options,
                    entity.getDifficulty(),
                    entity.getSortOrder());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to deserialize quiz options", ex);
        }
    }

    private AlgorithmEntity findAlgorithmOrThrow(String slug) {
        return algorithmRepository
                .findBySlug(slug)
                .orElseThrow(
                        () ->
                                new DomainException(
                                        "Algorithm not found: " + slug,
                                        HttpStatus.NOT_FOUND,
                                        "ALGORITHM_NOT_FOUND"));
    }

    private AlgorithmVersionEntity findPublishedVersionOrThrow(AlgorithmEntity algo) {
        return versionRepository
                .findByAlgorithmIdAndStatus(algo.getId(), "published")
                .orElseThrow(
                        () ->
                                new DomainException(
                                        "No published version for algorithm: " + algo.getSlug(),
                                        HttpStatus.NOT_FOUND,
                                        "ALGORITHM_VERSION_NOT_FOUND"));
    }

    private JsonNode parseJson(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse stored JSON", ex);
        }
    }
}
