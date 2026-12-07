package com.algolevel.content.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.content.dto.ContentSyncReport;
import com.algolevel.content.entity.AlgorithmEntity;
import com.algolevel.content.entity.AlgorithmVersionEntity;
import com.algolevel.content.entity.LevelEntity;
import com.algolevel.content.entity.LevelPrerequisiteEntity;
import com.algolevel.content.entity.PracticeProblemEntity;
import com.algolevel.content.entity.ProblemHintEntity;
import com.algolevel.content.entity.ProblemTestCaseEntity;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContentSyncService {

    private static final Logger log = LoggerFactory.getLogger(ContentSyncService.class);
    private static final Logger auditLog = LoggerFactory.getLogger("CONTENT_AUDIT");

    private final ContentValidationService validationService;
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
    private final String configuredContentDir;
    private final ContentCacheInvalidator cacheInvalidator;

    public ContentSyncService(
            ContentValidationService validationService,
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
            @Value("${app.content.directory:content/algorithms}") String configuredContentDir) {
        this(
                validationService,
                worldRepository,
                algorithmRepository,
                versionRepository,
                levelRepository,
                prerequisiteRepository,
                quizQuestionRepository,
                practiceProblemRepository,
                testCaseRepository,
                hintRepository,
                objectMapper,
                configuredContentDir,
                null);
    }

    @Autowired
    public ContentSyncService(
            ContentValidationService validationService,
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
            @Value("${app.content.directory:content/algorithms}") String configuredContentDir,
            ObjectProvider<ContentCacheInvalidator> cacheInvalidatorProvider) {
        this.validationService = validationService;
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
        this.configuredContentDir = configuredContentDir;
        this.cacheInvalidator =
                cacheInvalidatorProvider != null ? cacheInvalidatorProvider.getIfAvailable() : null;
    }

    @Transactional
    public ContentSyncReport syncFromConfiguredDirectory(String actor) {
        Path dir = resolveContentDirectory();
        if (dir == null) {
            throw new DomainException(
                    "Content directory not found: " + configuredContentDir,
                    HttpStatus.NOT_FOUND,
                    "CONTENT_DIR_NOT_FOUND");
        }
        return syncFromDirectory(dir, actor);
    }

    @Transactional
    public ContentSyncReport syncFromDirectory(Path dir, String actor) {
        List<Path> jsonFiles;
        try (Stream<Path> stream = Files.list(dir)) {
            jsonFiles =
                    stream.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json"))
                            .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                            .toList();
        } catch (IOException ex) {
            throw new DomainException(
                    "Failed to list content directory: " + ex.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "CONTENT_READ_ERROR");
        }

        // Parse & validate all files first before mutating DB
        Map<String, ParsedAlgorithmFile> parsedFiles = new LinkedHashMap<>();
        for (Path file : jsonFiles) {
            String filename = file.getFileName().toString();
            String rawJson;
            try {
                rawJson = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new DomainException(
                        "Failed to read " + filename + ": " + ex.getMessage(),
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "CONTENT_READ_ERROR");
            }
            JsonNode root = validationService.parseAndValidate(filename, rawJson);
            String hash = validationService.computeContentHash(root);
            String slug = root.get("identity").get("slug").asText();
            parsedFiles.put(slug, new ParsedAlgorithmFile(filename, root, hash));
        }

        int createdVersions = 0;
        int unchangedFiles = 0;
        List<String> syncedSlugs = new ArrayList<>();

        for (Map.Entry<String, ParsedAlgorithmFile> entry : parsedFiles.entrySet()) {
            String slug = entry.getKey();
            ParsedAlgorithmFile parsed = entry.getValue();
            boolean created = upsertAlgorithmAndVersion(parsed.root(), parsed.contentHash());
            if (created) {
                createdVersions++;
                syncedSlugs.add(slug);
            } else {
                unchangedFiles++;
            }
        }

        // Second pass: sync level prerequisites after all levels exist
        for (ParsedAlgorithmFile parsed : parsedFiles.values()) {
            syncLevelPrerequisites(parsed.root());
        }

        if (createdVersions > 0 && cacheInvalidator != null) {
            cacheInvalidator.evictAfterSync(syncedSlugs);
        }

        auditLog.info(
                "event=CONTENT_SYNC actor={} filesScanned={} createdVersions={} unchanged={}"
                        + " requestId={}",
                actor,
                parsedFiles.size(),
                createdVersions,
                unchangedFiles,
                MDC.get("X-Request-Id"));
        log.info(
                "Content sync complete: scanned={} created={} unchanged={}",
                parsedFiles.size(),
                createdVersions,
                unchangedFiles);

        return new ContentSyncReport(
                parsedFiles.size(), createdVersions, unchangedFiles, syncedSlugs);
    }

    private boolean upsertAlgorithmAndVersion(JsonNode root, String contentHash) {
        JsonNode identity = root.get("identity");
        String slug = identity.get("slug").asText();
        String title = identity.get("title").asText();
        String worldSlug = identity.get("world").asText();
        String category = identity.get("category").asText();
        String difficulty = identity.get("difficulty").asText();
        int order = identity.get("order").asInt();
        String reviewedBy =
                root.path("reviewed_by").isNull() ? null : root.path("reviewed_by").asText(null);

        WorldEntity world = ensureWorld(worldSlug);
        Instant now = Instant.now();

        AlgorithmEntity algorithm =
                algorithmRepository
                        .findBySlug(slug)
                        .orElseGet(
                                () ->
                                        algorithmRepository.save(
                                                new AlgorithmEntity(
                                                        UuidV7Generator.next(),
                                                        world.getId(),
                                                        slug,
                                                        category,
                                                        difficulty,
                                                        now,
                                                        now)));

        Optional<AlgorithmVersionEntity> currentPublished =
                versionRepository.findByAlgorithmIdAndStatus(algorithm.getId(), "published");

        if (currentPublished.isPresent()
                && contentHash.equals(currentPublished.get().getContentHash())) {
            upsertLevel(world.getId(), algorithm.getId(), slug, title, order, now);
            return false;
        }

        if (currentPublished.isPresent()) {
            AlgorithmVersionEntity prev = currentPublished.get();
            prev.setStatus("archived");
            versionRepository.saveAndFlush(prev);
        }

        int nextVersionNumber =
                versionRepository
                        .findTopByAlgorithmIdOrderByVersionNumberDesc(algorithm.getId())
                        .map(v -> v.getVersionNumber() + 1)
                        .orElse(1);

        String bodyJson;
        try {
            bodyJson = objectMapper.writeValueAsString(root);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize algorithm body", ex);
        }

        AlgorithmVersionEntity newVersion =
                versionRepository.save(
                        new AlgorithmVersionEntity(
                                UuidV7Generator.next(),
                                algorithm.getId(),
                                nextVersionNumber,
                                title,
                                contentHash,
                                "published",
                                bodyJson,
                                reviewedBy,
                                now,
                                now));

        algorithm.setWorldId(world.getId());
        algorithm.setCategory(category);
        algorithm.setDifficulty(difficulty);
        algorithm.setPublishedVersionId(newVersion.getId());
        algorithm.setUpdatedAt(now);
        algorithmRepository.save(algorithm);

        persistQuizQuestions(newVersion.getId(), root.get("quiz"));
        persistPracticeProblems(newVersion.getId(), root.get("practice"));
        upsertLevel(world.getId(), algorithm.getId(), slug, title, order, now);
        return true;
    }

    private void persistQuizQuestions(UUID versionId, JsonNode quizArray) {
        int order = 1;
        for (JsonNode q : quizArray) {
            try {
                String optionsJson = objectMapper.writeValueAsString(q.get("options"));
                quizQuestionRepository.save(
                        new QuizQuestionEntity(
                                UuidV7Generator.next(),
                                versionId,
                                q.get("id").asText(),
                                q.get("prompt").asText(),
                                optionsJson,
                                q.get("correct_option_key").asText(),
                                q.get("explanation").asText(),
                                q.get("difficulty").asText(),
                                order++));
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to persist quiz question", ex);
            }
        }
    }

    private void persistPracticeProblems(UUID versionId, JsonNode practiceArray) {
        int probOrder = 1;
        for (JsonNode p : practiceArray) {
            try {
                String starterJson = objectMapper.writeValueAsString(p.get("starter_code"));
                PracticeProblemEntity problem =
                        practiceProblemRepository.save(
                                new PracticeProblemEntity(
                                        UuidV7Generator.next(),
                                        versionId,
                                        p.get("slug").asText(),
                                        p.get("title").asText(),
                                        p.get("difficulty").asText(),
                                        p.get("prompt_md").asText(),
                                        starterJson,
                                        probOrder++));

                int tcOrder = 1;
                for (JsonNode tc : p.get("test_cases")) {
                    testCaseRepository.save(
                            new ProblemTestCaseEntity(
                                    UuidV7Generator.next(),
                                    problem.getId(),
                                    tc.get("label").asText(),
                                    objectMapper.writeValueAsString(tc.get("input")),
                                    objectMapper.writeValueAsString(tc.get("expected_output")),
                                    tc.get("is_hidden").asBoolean(false),
                                    tcOrder++));
                }

                int hintOrder = 1;
                for (JsonNode h : p.get("hints")) {
                    hintRepository.save(
                            new ProblemHintEntity(
                                    UuidV7Generator.next(),
                                    problem.getId(),
                                    h.asText(),
                                    hintOrder++));
                }
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to persist practice problem", ex);
            }
        }
    }

    private void upsertLevel(
            UUID worldId, UUID algorithmId, String slug, String title, int order, Instant now) {
        LevelEntity level =
                levelRepository
                        .findBySlug(slug)
                        .orElseGet(
                                () ->
                                        new LevelEntity(
                                                UuidV7Generator.next(),
                                                worldId,
                                                algorithmId,
                                                slug,
                                                title,
                                                order,
                                                now));
        level.setWorldId(worldId);
        level.setTitle(title);
        level.setSortOrder(order);
        levelRepository.save(level);
    }

    private void syncLevelPrerequisites(JsonNode root) {
        JsonNode identity = root.get("identity");
        String slug = identity.get("slug").asText();
        LevelEntity level = levelRepository.findBySlug(slug).orElse(null);
        if (level == null) {
            return;
        }
        prerequisiteRepository.deleteAllByIdLevelId(level.getId());
        for (JsonNode prereqNode : identity.path("prerequisites")) {
            String prereqSlug = prereqNode.asText();
            levelRepository
                    .findBySlug(prereqSlug)
                    .ifPresent(
                            prereqLevel ->
                                    prerequisiteRepository.save(
                                            new LevelPrerequisiteEntity(
                                                    level.getId(), prereqLevel.getId())));
        }
    }

    private WorldEntity ensureWorld(String worldSlug) {
        return worldRepository
                .findBySlug(worldSlug)
                .orElseGet(
                        () -> {
                            boolean isDsa = "dsa".equals(worldSlug);
                            return worldRepository.save(
                                    new WorldEntity(
                                            UuidV7Generator.next(),
                                            worldSlug,
                                            isDsa
                                                    ? "Data Structures & Algorithms"
                                                    : "Design & Analysis of Algorithms",
                                            isDsa
                                                    ? "Core searching, sorting, trees, and graph"
                                                            + " traversal patterns."
                                                    : "Divide and conquer, recurrence analysis,"
                                                            + " greedy, and dynamic programming.",
                                            isDsa ? 1 : 2,
                                            true,
                                            Instant.now()));
                        });
    }

    public Path resolveContentDirectory() {
        List<Path> candidates =
                List.of(
                        Paths.get(configuredContentDir),
                        Paths.get("../../content/algorithms"),
                        Paths.get("content/algorithms"));
        for (Path candidate : candidates) {
            Path normalized = candidate.toAbsolutePath().normalize();
            if (Files.isDirectory(normalized)) {
                return normalized;
            }
        }
        return null;
    }

    private record ParsedAlgorithmFile(String filename, JsonNode root, String contentHash) {}
}
