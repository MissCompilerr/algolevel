package com.algolevel.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.algolevel.auth.service.JwtService;
import com.algolevel.common.exception.DomainException;
import com.algolevel.content.dto.ContentSyncReport;
import com.algolevel.content.service.ContentSyncService;
import com.algolevel.user.dto.UserAuthSnapshot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ContentPipelineIntegrationTest {

    @Autowired private ContentSyncService syncService;
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;

    @TempDir Path tempDir;

    private static String buildSampleJson(String summaryText) {
        StringBuilder quiz = new StringBuilder("[");
        for (int i = 1; i <= 8; i++) {
            if (i > 1) quiz.append(",");
            quiz.append(
                    """
                    {"id":"q%d","prompt":"Q%d?","options":[{"key":"a","text":"A"},{"key":"b","text":"B"}],"correct_option_key":"a","explanation":"Secret explanation %d","difficulty":"easy"}
                    """
                            .formatted(i, i, i));
        }
        quiz.append("]");

        return """
        {
          "schema_version": 1,
          "reviewed_by": "reviewer-1",
          "identity": {
            "slug": "test-bin-search",
            "title": "Test Binary Search",
            "world": "dsa",
            "category": "searching",
            "difficulty": "beginner",
            "tags": ["array"],
            "prerequisites": [],
            "order": 99
          },
          "concept": {
            "summary": "%s",
            "intuition": "Check middle element and halve search space.",
            "real_world_uses": ["Sorted lookup"],
            "complexity": {"best": "O(1)", "average": "O(log n)", "worst": "O(log n)", "space": "O(1)"},
            "common_mistakes": ["Overflow"]
          },
          "visualization": {
            "renderer": "array",
            "default_input": {"nums": [1, 2, 3], "target": 2},
            "input_constraints": {"maxLength": 20},
            "legend": [{"key": "mid", "label": "Mid", "color": "#3b82f6"}]
          },
          "code": {
            "python": {"source": "def bs(a, t):\\n  return 0", "line_explanations": {"1": "def"}, "line_map": {"mid": 1}},
            "java": {"source": "class S { int bs() { return 0; } }", "line_explanations": {"1": "cls"}, "line_map": {"mid": 1}},
            "cpp": {"source": "int bs() { return 0; }", "line_explanations": {"1": "fn"}, "line_map": {"mid": 1}}
          },
          "reference": {
            "language": "python",
            "source": "def binary_search(nums, target):\\n    return 0",
            "semantic_state_vars": ["lo", "hi", "mid"],
            "test_inputs": [{"label": "basic", "input": {"nums": [1, 2], "target": 2}, "expected_output": 1}]
          },
          "learn_in_languages": {
            "python": {"title": "bisect", "notes": "Use bisect_left.", "standard_library": "bisect", "gotchas": ["Sorted"]},
            "java": {"title": "Arrays.binarySearch", "notes": "Overflow trap.", "standard_library": "Arrays.binarySearch", "gotchas": ["Neg"]},
            "cpp": {"title": "std::binary_search", "notes": "Use lower_bound.", "standard_library": "<algorithm>", "gotchas": ["Iter"]}
          },
          "quiz": %s,
          "practice": [
            {
              "slug": "p1",
              "title": "Practice 1",
              "difficulty": "easy",
              "prompt_md": "Find target in sorted array.",
              "starter_code": {"python": "def solve(): pass", "java": "class Solution {}", "cpp": "int solve() {}"},
              "hints": ["Track lo and hi."],
              "test_cases": [
                {"label": "visible", "input": {"nums": [1, 2], "target": 2}, "expected_output": 1, "is_hidden": false},
                {"label": "secret-hidden", "input": {"nums": [1, 2, 3], "target": 9}, "expected_output": -1, "is_hidden": true}
              ]
            }
          ]
        }
        """
                .formatted(summaryText, quiz);
    }

    @Test
    void idempotentSyncVersioningQuizPrivacyAndRoleGuards() throws Exception {
        Path file = tempDir.resolve("test-bin-search.json");
        Files.writeString(file, buildSampleJson("Initial summary for binary search."));

        // 1. First sync creates v1
        ContentSyncReport r1 = syncService.syncFromDirectory(tempDir, "test");
        assertThat(r1.createdVersions()).isEqualTo(1);
        assertThat(r1.unchangedFiles()).isEqualTo(0);

        // 2. Second sync with identical content is idempotent (0 new versions)
        ContentSyncReport r2 = syncService.syncFromDirectory(tempDir, "test");
        assertThat(r2.createdVersions()).isEqualTo(0);
        assertThat(r2.unchangedFiles()).isEqualTo(1);

        // 3. Modified content creates v2 and archives v1
        Files.writeString(file, buildSampleJson("Updated summary for binary search v2."));
        ContentSyncReport r3 = syncService.syncFromDirectory(tempDir, "test");
        assertThat(r3.createdVersions()).isEqualTo(1);

        // 4. Invalid file is rejected
        Path badFile = tempDir.resolve("bad.json");
        Files.writeString(badFile, "{\"schema_version\": 99}");
        assertThatThrownBy(() -> syncService.syncFromDirectory(tempDir, "test"))
                .isInstanceOf(DomainException.class);
        Files.deleteIfExists(badFile);

        // 5. Public endpoints return ETag, Cache-Control, and zero quiz answer leaks
        mockMvc.perform(get("/api/v1/worlds"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].slug").value("dsa"));

        mockMvc.perform(get("/api/v1/worlds/dsa/levels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].algorithmSlug").value("test-bin-search"));

        MvcResult algoRes =
                mockMvc.perform(get("/api/v1/algorithms/test-bin-search"))
                        .andExpect(status().isOk())
                        .andExpect(header().exists(HttpHeaders.ETAG))
                        .andExpect(jsonPath("$.data.versionNumber").value(2))
                        .andReturn();
        assertThat(algoRes.getResponse().getContentAsString())
                .doesNotContain("correct_option_key")
                .doesNotContain("Secret explanation");

        MvcResult quizRes =
                mockMvc.perform(get("/api/v1/algorithms/test-bin-search/quiz"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.questions.length()").value(8))
                        .andReturn();
        assertThat(quizRes.getResponse().getContentAsString())
                .doesNotContain("correctOptionKey")
                .doesNotContain("correct_option_key")
                .doesNotContain("Secret explanation");

        MvcResult practiceRes =
                mockMvc.perform(get("/api/v1/algorithms/test-bin-search/practice"))
                        .andExpect(status().isOk())
                        .andReturn();
        assertThat(practiceRes.getResponse().getContentAsString())
                .contains("visible")
                .doesNotContain("secret-hidden");

        // 6. Editor-only endpoint rejects STUDENT (403) and allows CONTENT_EDITOR (200)
        String studentJwt =
                jwtService.issueAccessToken(
                        new UserAuthSnapshot(
                                UUID.randomUUID(),
                                "s@example.com",
                                "stud",
                                "h",
                                true,
                                true,
                                0,
                                null,
                                Set.of("STUDENT"),
                                Instant.now()));
        String editorJwt =
                jwtService.issueAccessToken(
                        new UserAuthSnapshot(
                                UUID.randomUUID(),
                                "e@example.com",
                                "ed",
                                "h",
                                true,
                                true,
                                0,
                                null,
                                Set.of("CONTENT_EDITOR"),
                                Instant.now()));

        mockMvc.perform(
                        get("/api/v1/admin/content/versions")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        get("/api/v1/admin/content/versions")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }
}
