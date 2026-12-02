package com.algolevel.content.service;

import com.algolevel.common.exception.DomainException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ContentValidationService {

    private static final Set<String> REQUIRED_ROOT_KEYS =
            Set.of(
                    "schema_version",
                    "identity",
                    "concept",
                    "visualization",
                    "code",
                    "reference",
                    "learn_in_languages",
                    "quiz",
                    "practice");

    private static final Set<String> VALID_WORLDS = Set.of("dsa", "daa");
    private static final Set<String> VALID_RENDERERS = Set.of("array", "graph", "recursion-tree");

    private final ObjectMapper canonicalMapper;

    public ContentValidationService(ObjectMapper objectMapper) {
        this.canonicalMapper =
                objectMapper.copy().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    public JsonNode parseAndValidate(String filename, String rawJson) {
        JsonNode root;
        try {
            root = canonicalMapper.readTree(rawJson);
        } catch (Exception ex) {
            throw new DomainException(
                    "Invalid JSON in content file " + filename + ": " + ex.getMessage(),
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CONTENT_JSON");
        }

        if (root == null || !root.isObject()) {
            throw invalid(filename, "Root must be a JSON object");
        }

        for (String key : REQUIRED_ROOT_KEYS) {
            if (!root.has(key) || root.get(key).isNull()) {
                throw invalid(filename, "Missing required field: " + key);
            }
        }

        if (root.get("schema_version").asInt(-1) != 1) {
            throw invalid(filename, "schema_version must be 1");
        }

        JsonNode identity = root.get("identity");
        String slug = requireNonBlank(filename, identity, "slug");
        requireNonBlank(filename, identity, "title");
        String world = requireNonBlank(filename, identity, "world");
        if (!VALID_WORLDS.contains(world)) {
            throw invalid(filename, "identity.world must be 'dsa' or 'daa'");
        }
        requireNonBlank(filename, identity, "category");
        requireNonBlank(filename, identity, "difficulty");
        if (identity.path("order").asInt(0) < 1) {
            throw invalid(filename, "identity.order must be >= 1");
        }
        if (filename != null && !filename.equals(slug + ".json")) {
            throw invalid(filename, "Filename must match identity.slug (" + slug + ".json)");
        }

        String renderer = requireNonBlank(filename, root.get("visualization"), "renderer");
        if (!VALID_RENDERERS.contains(renderer)) {
            throw invalid(filename, "Invalid visualization.renderer: " + renderer);
        }

        JsonNode code = root.get("code");
        for (String lang : Set.of("python", "java", "cpp")) {
            if (!code.has(lang) || code.get(lang).path("source").asText("").isBlank()) {
                throw invalid(filename, "code." + lang + ".source is required");
            }
        }

        JsonNode reference = root.get("reference");
        if (!"python".equals(reference.path("language").asText())
                || reference.path("source").asText("").isBlank()) {
            throw invalid(filename, "reference must specify python language and source");
        }

        JsonNode quiz = root.get("quiz");
        if (!quiz.isArray() || quiz.size() < 8) {
            throw invalid(filename, "quiz must contain at least 8 questions");
        }
        for (JsonNode q : quiz) {
            String correctKey = requireNonBlank(filename, q, "correct_option_key");
            Set<String> optionKeys = new HashSet<>();
            for (JsonNode opt : q.path("options")) {
                optionKeys.add(opt.path("key").asText());
            }
            if (!optionKeys.contains(correctKey)) {
                throw invalid(
                        filename,
                        "Quiz question '"
                                + q.path("id").asText()
                                + "' correct_option_key not found in options");
            }
        }

        JsonNode practice = root.get("practice");
        if (!practice.isArray() || practice.isEmpty()) {
            throw invalid(filename, "practice must contain at least 1 problem");
        }

        return root;
    }

    public String computeContentHash(JsonNode root) {
        try {
            String canonical = canonicalMapper.writeValueAsString(root);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to canonicalize content JSON", ex);
        }
    }

    private static String requireNonBlank(String filename, JsonNode node, String field) {
        String val = node.path(field).asText("");
        if (val.isBlank()) {
            throw invalid(filename, "Missing or blank field: " + field);
        }
        return val;
    }

    private static DomainException invalid(String filename, String reason) {
        return new DomainException(
                "Content validation failed for " + filename + ": " + reason,
                HttpStatus.BAD_REQUEST,
                "INVALID_CONTENT_SCHEMA");
    }
}
