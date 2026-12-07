package com.algolevel.content.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.content.config.ContentCacheConfig;
import com.algolevel.content.dto.AlgorithmDetailResponse;
import com.algolevel.content.dto.AlgorithmPracticeResponse;
import com.algolevel.content.dto.AlgorithmQuizResponse;
import com.algolevel.content.dto.ContentVersionSummary;
import com.algolevel.content.dto.LevelProgressMeta;
import com.algolevel.content.dto.LevelSummary;
import com.algolevel.content.dto.PracticeProblemPublicSummary;
import com.algolevel.content.dto.PracticeProblemSpec;
import com.algolevel.content.dto.QuizGradingPayload;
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
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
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
    private final MeterRegistry meterRegistry;
    private final CacheManager cacheManager;

    @Autowired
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
            ObjectMapper objectMapper,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            ObjectProvider<CacheManager> cacheManagerProvider) {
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
        this.meterRegistry =
                meterRegistryProvider != null ? meterRegistryProvider.getIfAvailable() : null;
        this.cacheManager =
                cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
    }

    @Cacheable(cacheNames = ContentCacheConfig.WORLDS_CACHE, key = "'all'", sync = true)
    @Transactional(readOnly = true)
    public List<WorldSummary> listWorlds() {
        return timeDbQuery(
                "worlds",
                () ->
                        worldRepository.findAllByPublishedTrueOrderBySortOrderAsc().stream()
                                .map(
                                        w ->
                                                new WorldSummary(
                                                        w.getId(),
                                                        w.getSlug(),
                                                        w.getTitle(),
                                                        w.getDescription(),
                                                        w.getSortOrder()))
                                .toList());
    }

    @Cacheable(cacheNames = ContentCacheConfig.LEVELS_CACHE, key = "#worldSlug", sync = true)
    @Transactional(readOnly = true)
    public List<LevelSummary> listWorldLevels(String worldSlug) {
        return timeDbQuery(
                "levels",
                () -> {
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
                            levels.stream()
                                    .collect(
                                            Collectors.toMap(
                                                    LevelEntity::getId, LevelEntity::getSlug));
                    Map<UUID, List<String>> prereqsByLevelId =
                            prerequisiteRepository.findAllByIdLevelIdIn(levelIds).stream()
                                    .collect(
                                            Collectors.groupingBy(
                                                    p -> p.getId().getLevelId(),
                                                    Collectors.mapping(
                                                            p ->
                                                                    levelSlugById.getOrDefault(
                                                                            p.getId()
                                                                                    .getPrerequisiteLevelId(),
                                                                            ""),
                                                            Collectors.filtering(
                                                                    s -> !s.isBlank(),
                                                                    Collectors.toList()))));

                    Map<UUID, AlgorithmEntity> algosById =
                            algorithmRepository
                                    .findAllById(
                                            levels.stream()
                                                    .map(LevelEntity::getAlgorithmId)
                                                    .toList())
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
                                                prereqsByLevelId.getOrDefault(
                                                        l.getId(), List.of()));
                                    })
                            .toList();
                });
    }

    @Transactional(readOnly = true)
    public AlgorithmDetailResponse getPublishedAlgorithm(String slug) {
        return timeDbQuery(
                "algorithm",
                () -> {
                    AlgorithmEntity algo = findAlgorithmOrThrow(slug);
                    AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
                    String cacheKey = slug + ":v" + version.getId();
                    Cache cache =
                            cacheManager != null
                                    ? cacheManager.getCache(ContentCacheConfig.ALGORITHM_CACHE)
                                    : null;
                    if (cache != null) {
                        return cache.get(
                                cacheKey, () -> buildAlgorithmDetailResponse(algo, version));
                    }
                    return buildAlgorithmDetailResponse(algo, version);
                });
    }

    private AlgorithmDetailResponse buildAlgorithmDetailResponse(
            AlgorithmEntity algo, AlgorithmVersionEntity version) {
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

    private <T> T timeDbQuery(String queryName, Supplier<T> supplier) {
        if (meterRegistry == null) {
            return supplier.get();
        }
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            return supplier.get();
        } finally {
            sample.stop(
                    Timer.builder("algolevel.content.query.duration")
                            .description(
                                    "Database query and mapping duration for public content"
                                            + " endpoints")
                            .tag("query", queryName)
                            .publishPercentileHistogram()
                            .register(meterRegistry));
        }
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
    public List<PracticeProblemPublicSummary> getPublicPracticeSummaries(String algorithmSlug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(algorithmSlug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
        String cacheKey = algorithmSlug + ":v" + version.getId();
        Cache cache =
                cacheManager != null
                        ? cacheManager.getCache(ContentCacheConfig.PRACTICE_PUBLIC_CACHE)
                        : null;
        if (cache != null) {
            return cache.get(cacheKey, () -> loadPublicPracticeSummaries(algo, version));
        }
        return loadPublicPracticeSummaries(algo, version);
    }

    private List<PracticeProblemPublicSummary> loadPublicPracticeSummaries(
            AlgorithmEntity algo, AlgorithmVersionEntity version) {
        return practiceProblemRepository
                .findAllByAlgorithmVersionIdOrderBySortOrderAsc(version.getId())
                .stream()
                .map(
                        p ->
                                new PracticeProblemPublicSummary(
                                        p.getId(),
                                        algo.getId(),
                                        algo.getSlug(),
                                        p.getSlug(),
                                        p.getTitle(),
                                        p.getDifficulty(),
                                        p.getSortOrder()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PracticeProblemPublicSummary> getPublicPracticeSummaries(String algorithmSlug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(algorithmSlug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
        String cacheKey = algorithmSlug + ":v" + version.getId();
        Cache cache =
                cacheManager != null
                        ? cacheManager.getCache(ContentCacheConfig.PRACTICE_PUBLIC_CACHE)
                        : null;
        if (cache != null) {
            return cache.get(
                    cacheKey, () -> loadPublicPracticeSummaries(algo, version));
        }
        return loadPublicPracticeSummaries(algo, version);
    }

    private List<PracticeProblemPublicSummary> loadPublicPracticeSummaries(
            AlgorithmEntity algo, AlgorithmVersionEntity version) {
        return practiceProblemRepository
                .findAllByAlgorithmVersionIdOrderBySortOrderAsc(version.getId())
                .stream()
                .map(
                        p ->
                                new PracticeProblemPublicSummary(
                                        p.getId(),
                                        algo.getId(),
                                        algo.getSlug(),
                                        p.getSlug(),
                                        p.getTitle(),
                                        p.getDifficulty(),
                                        p.getSortOrder()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PracticeProblemSpec> getPracticeProblemsForAlgorithm(String algorithmSlug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(algorithmSlug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
        return practiceProblemRepository
                .findAllByAlgorithmVersionIdOrderBySortOrderAsc(version.getId())
                .stream()
                .map(p -> toProblemSpec(algo.getId(), algo.getSlug(), p))
                .toList();
    }

    @Transactional(readOnly = true)
    public PracticeProblemSpec getPracticeProblemById(UUID problemId) {
        PracticeProblemEntity problem =
                practiceProblemRepository
                        .findById(problemId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Practice problem not found",
                                                HttpStatus.NOT_FOUND,
                                                "PROBLEM_NOT_FOUND"));
        AlgorithmVersionEntity version =
                versionRepository
                        .findById(problem.getAlgorithmVersionId())
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Algorithm version not found",
                                                HttpStatus.NOT_FOUND,
                                                "VERSION_NOT_FOUND"));
        AlgorithmEntity algo =
                algorithmRepository
                        .findById(version.getAlgorithmId())
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Algorithm not found",
                                                HttpStatus.NOT_FOUND,
                                                "ALGORITHM_NOT_FOUND"));
        return toProblemSpec(algo.getId(), algo.getSlug(), problem);
    }

    @Transactional(readOnly = true)
    public List<UUID> getPracticeProblemIdsForAlgorithm(UUID algorithmId) {
        return versionRepository
                .findByAlgorithmIdAndStatus(algorithmId, "PUBLISHED")
                .map(
                        v ->
                                practiceProblemRepository
                                        .findAllByAlgorithmVersionIdOrderBySortOrderAsc(v.getId())
                                        .stream()
                                        .map(PracticeProblemEntity::getId)
                                        .toList())
                .orElse(List.of());
    }

    private PracticeProblemSpec toProblemSpec(
            UUID algorithmId, String algorithmSlug, PracticeProblemEntity p) {
        List<String> hints =
                hintRepository.findAllByPracticeProblemIdOrderBySortOrderAsc(p.getId()).stream()
                        .map(ProblemHintEntity::getHintText)
                        .toList();
        List<PracticeProblemSpec.PracticeTestCaseSpec> testCases =
                testCaseRepository.findAllByPracticeProblemIdOrderBySortOrderAsc(p.getId()).stream()
                        .map(
                                tc ->
                                        new PracticeProblemSpec.PracticeTestCaseSpec(
                                                tc.getId(),
                                                tc.getLabel(),
                                                parseJsonNode(tc.getInputPayload()),
                                                parseJsonNode(tc.getExpectedOutput()),
                                                tc.isHidden(),
                                                tc.getSortOrder()))
                        .toList();
        Map<String, String> starterCode = parseStringMap(p.getStarterCode());
        RichPracticeMeta rich = loadRichMeta(algorithmSlug, p.getSlug());
        return new PracticeProblemSpec(
                p.getId(),
                algorithmId,
                algorithmSlug,
                p.getSlug(),
                p.getTitle(),
                p.getDifficulty(),
                p.getPromptMd(),
                rich.inputFormat(),
                rich.outputFormat(),
                rich.constraints(),
                starterCode,
                rich.referenceSolution(),
                p.getSortOrder(),
                hints,
                testCases);
    }

    private JsonNode parseJsonNode(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            return objectMapper.nullNode();
        }
    }

    private Map<String, String> parseStringMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private record RichPracticeMeta(
            String inputFormat,
            String outputFormat,
            List<String> constraints,
            Map<String, String> referenceSolution) {}

    private RichPracticeMeta loadRichMeta(String algorithmSlug, String problemSlug) {
        java.nio.file.Path[] candidates = {
            java.nio.file.Path.of("content/algorithms", algorithmSlug + ".json"),
            java.nio.file.Path.of("../../content/algorithms", algorithmSlug + ".json"),
            java.nio.file.Path.of("/app/content/algorithms", algorithmSlug + ".json")
        };
        for (java.nio.file.Path candidate : candidates) {
            if (java.nio.file.Files.isRegularFile(candidate)) {
                try {
                    JsonNode root = objectMapper.readTree(candidate.toFile());
                    JsonNode practiceArr = root.get("practice");
                    if (practiceArr != null && practiceArr.isArray()) {
                        for (JsonNode node : practiceArr) {
                            if (problemSlug.equals(node.path("slug").asText())) {
                                String inFmt = node.path("input_format").asText("");
                                String outFmt = node.path("output_format").asText("");
                                List<String> constraints =
                                        node.has("constraints") && node.get("constraints").isArray()
                                                ? objectMapper.convertValue(
                                                        node.get("constraints"),
                                                        new TypeReference<>() {})
                                                : List.of();
                                Map<String, String> refSol =
                                        node.has("reference_solution")
                                                        && node.get("reference_solution").isObject()
                                                ? objectMapper.convertValue(
                                                        node.get("reference_solution"),
                                                        new TypeReference<>() {})
                                                : Map.of();
                                return new RichPracticeMeta(inFmt, outFmt, constraints, refSol);
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // Fall back to empty metadata if file cannot be read
                }
            }
        }
        return new RichPracticeMeta("", "", List.of(), Map.of());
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

    @Transactional(readOnly = true)
    public QuizGradingPayload getQuizGradingPayload(String algorithmSlug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(algorithmSlug);
        AlgorithmVersionEntity version = findPublishedVersionOrThrow(algo);
        return buildQuizGradingPayload(algo, version);
    }

    @Transactional(readOnly = true)
    public QuizGradingPayload getQuizGradingPayloadByVersion(UUID algorithmId, UUID versionId) {
        AlgorithmEntity algo =
                algorithmRepository
                        .findById(algorithmId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Algorithm not found",
                                                HttpStatus.NOT_FOUND,
                                                "ALGORITHM_NOT_FOUND"));
        AlgorithmVersionEntity version =
                versionRepository
                        .findById(versionId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Algorithm version not found",
                                                HttpStatus.NOT_FOUND,
                                                "ALGORITHM_VERSION_NOT_FOUND"));
        return buildQuizGradingPayload(algo, version);
    }

    @Transactional(readOnly = true)
    public List<LevelProgressMeta> listWorldLevelMeta(String worldSlug) {
        WorldEntity world =
                worldRepository
                        .findBySlug(worldSlug)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "World not found: " + worldSlug,
                                                HttpStatus.NOT_FOUND,
                                                "WORLD_NOT_FOUND"));
        List<LevelEntity> levels =
                levelRepository.findAllByWorldIdOrderBySortOrderAsc(world.getId());
        return toLevelProgressMetaList(levels, Map.of(world.getId(), world.getSlug()));
    }

    @Transactional(readOnly = true)
    public List<LevelProgressMeta> listAllLevelMeta() {
        Map<UUID, String> worldSlugById =
                worldRepository.findAllByPublishedTrueOrderBySortOrderAsc().stream()
                        .collect(Collectors.toMap(WorldEntity::getId, WorldEntity::getSlug));
        List<LevelEntity> levels = levelRepository.findAll();
        return toLevelProgressMetaList(levels, worldSlugById);
    }

    @Transactional(readOnly = true)
    public LevelProgressMeta getLevelMetaByAlgorithmSlug(String algorithmSlug) {
        AlgorithmEntity algo = findAlgorithmOrThrow(algorithmSlug);
        return listAllLevelMeta().stream()
                .filter(m -> m.algorithmId().equals(algo.getId()))
                .findFirst()
                .orElseThrow(
                        () ->
                                new DomainException(
                                        "Level not found for algorithm: " + algorithmSlug,
                                        HttpStatus.NOT_FOUND,
                                        "LEVEL_NOT_FOUND"));
    }

    private QuizGradingPayload buildQuizGradingPayload(
            AlgorithmEntity algo, AlgorithmVersionEntity version) {
        List<QuizGradingPayload.QuizQuestionKey> keys =
                quizQuestionRepository
                        .findAllByAlgorithmVersionIdOrderBySortOrderAsc(version.getId())
                        .stream()
                        .map(
                                q -> {
                                    try {
                                        List<AlgorithmQuizResponse.QuizOptionDto> options =
                                                objectMapper.readValue(
                                                        q.getOptions(), new TypeReference<>() {});
                                        return new QuizGradingPayload.QuizQuestionKey(
                                                q.getId(),
                                                q.getQuestionKey(),
                                                q.getPrompt(),
                                                options,
                                                q.getCorrectOptionKey(),
                                                q.getExplanation(),
                                                q.getDifficulty(),
                                                q.getSortOrder());
                                    } catch (Exception ex) {
                                        throw new IllegalStateException(
                                                "Failed to deserialize quiz options", ex);
                                    }
                                })
                        .toList();
        return new QuizGradingPayload(
                algo.getId(), algo.getSlug(), version.getId(), version.getTitle(), keys);
    }

    private List<LevelProgressMeta> toLevelProgressMetaList(
            List<LevelEntity> levels, Map<UUID, String> worldSlugById) {
        Map<UUID, AlgorithmEntity> algoById =
                algorithmRepository.findAll().stream()
                        .collect(Collectors.toMap(AlgorithmEntity::getId, a -> a));
        Map<UUID, String> levelSlugById =
                levelRepository.findAll().stream()
                        .collect(Collectors.toMap(LevelEntity::getId, LevelEntity::getSlug));

        return levels.stream()
                .map(
                        l -> {
                            AlgorithmEntity algo = algoById.get(l.getAlgorithmId());
                            UUID publishedVerId =
                                    versionRepository
                                            .findByAlgorithmIdAndStatus(
                                                    l.getAlgorithmId(), "published")
                                            .map(AlgorithmVersionEntity::getId)
                                            .orElse(null);
                            List<UUID> prereqIds =
                                    prerequisiteRepository
                                            .findAllByIdLevelIdIn(List.of(l.getId()))
                                            .stream()
                                            .map(p -> p.getId().getPrerequisiteLevelId())
                                            .toList();
                            List<String> prereqSlugs =
                                    prereqIds.stream()
                                            .map(id -> levelSlugById.getOrDefault(id, ""))
                                            .filter(s -> !s.isEmpty())
                                            .toList();
                            return new LevelProgressMeta(
                                    l.getId(),
                                    l.getSlug(),
                                    l.getTitle(),
                                    l.getWorldId(),
                                    worldSlugById.getOrDefault(l.getWorldId(), "dsa"),
                                    l.getAlgorithmId(),
                                    algo != null ? algo.getSlug() : l.getSlug(),
                                    publishedVerId,
                                    algo != null ? algo.getCategory() : "",
                                    algo != null ? algo.getDifficulty() : "beginner",
                                    l.getSortOrder(),
                                    prereqIds,
                                    prereqSlugs);
                        })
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
