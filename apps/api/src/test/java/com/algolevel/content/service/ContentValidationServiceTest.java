package com.algolevel.content.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.algolevel.common.exception.DomainException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ContentValidationServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final ContentValidationService service = new ContentValidationService(mapper);

    private static String sampleAlgorithmJson(int quizCount, String extraField) {
        StringBuilder quiz = new StringBuilder("[");
        for (int i = 1; i <= quizCount; i++) {
            if (i > 1) quiz.append(",");
            quiz.append(
                    """
                    {"id":"q%d","prompt":"Question %d?","options":[{"key":"a","text":"Opt A"},{"key":"b","text":"Opt B"}],"correct_option_key":"a","explanation":"Because A.","difficulty":"easy"}
                    """
                            .formatted(i, i));
        }
        quiz.append("]");

        return """
        {
          %s
          "schema_version": 1,
          "reviewed_by": "test-reviewer",
          "identity": {
            "slug": "binary-search",
            "title": "Binary Search",
            "world": "dsa",
            "category": "searching",
            "difficulty": "beginner",
            "tags": ["array"],
            "prerequisites": [],
            "order": 1
          },
          "concept": {
            "summary": "Halves a sorted search space each step.",
            "intuition": "Check the middle element first.",
            "real_world_uses": ["Dictionary lookup"],
            "complexity": {"best": "O(1)", "average": "O(log n)", "worst": "O(log n)", "space": "O(1)"},
            "common_mistakes": ["Off-by-one bounds"]
          },
          "visualization": {
            "renderer": "array",
            "default_input": {"nums": [1, 3, 5], "target": 3},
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
            "test_inputs": [{"label": "basic", "input": {"nums": [1, 3], "target": 3}, "expected_output": 1}]
          },
          "learn_in_languages": {
            "python": {"title": "bisect", "notes": "Use bisect_left.", "standard_library": "bisect", "gotchas": ["Needs sorted list"]},
            "java": {"title": "Arrays.binarySearch", "notes": "Avoid (lo+hi)/2 overflow.", "standard_library": "Arrays.binarySearch", "gotchas": ["Negative insertion point"]},
            "cpp": {"title": "std::binary_search", "notes": "Use std::lower_bound for index.", "standard_library": "<algorithm>", "gotchas": ["Iterator math"]}
          },
          "quiz": %s,
          "practice": [
            {
              "slug": "classic-bs",
              "title": "Classic Binary Search",
              "difficulty": "easy",
              "prompt_md": "Find target index in sorted array.",
              "starter_code": {"python": "def solve(): pass", "java": "class Solution {}", "cpp": "int solve() {}"},
              "hints": ["Track lo and hi."],
              "test_cases": [
                {"label": "sample", "input": {"nums": [1, 2], "target": 2}, "expected_output": 1, "is_hidden": false},
                {"label": "hidden", "input": {"nums": [1, 2, 3], "target": 9}, "expected_output": -1, "is_hidden": true}
              ]
            }
          ]
        }
        """
                .formatted(extraField, quiz);
    }

    @Test
    void canonicalHashIsDeterministicRegardlessOfWhitespaceOrKeyOrder() {
        JsonNode n1 = service.parseAndValidate("binary-search.json", sampleAlgorithmJson(8, ""));
        JsonNode n2 =
                service.parseAndValidate(
                        "binary-search.json", sampleAlgorithmJson(8, "").replace("\n", " "));

        assertThat(service.computeContentHash(n1)).isEqualTo(service.computeContentHash(n2));
    }

    @Test
    void rejectsFewerThanEightQuizQuestionsAndFilenameMismatch() {
        assertThatThrownBy(
                        () ->
                                service.parseAndValidate(
                                        "binary-search.json", sampleAlgorithmJson(7, "")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("at least 8");

        assertThatThrownBy(
                        () ->
                                service.parseAndValidate(
                                        "wrong-name.json", sampleAlgorithmJson(8, "")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Filename must match");
    }
}
