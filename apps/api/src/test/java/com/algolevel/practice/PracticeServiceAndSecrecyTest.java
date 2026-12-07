package com.algolevel.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.common.security.ProgressActor;
import com.algolevel.content.dto.PracticeProblemSpec;
import com.algolevel.content.service.ContentQueryService;
import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionPort;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;
import com.algolevel.practice.repository.ProblemStatusRepository;
import com.algolevel.practice.repository.SubmissionRepository;
import com.algolevel.practice.service.PracticeRateLimitService;
import com.algolevel.practice.service.PracticeVerificationService;
import com.algolevel.progress.service.ProgressService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PracticeServiceAndSecrecyTest {

    private static final String HIDDEN_SENTINEL_INPUT = "999888777";
    private static final String HIDDEN_SENTINEL_EXPECTED = "123454321";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private FeatureFlagProperties featureFlags;
    @Autowired private PracticeRateLimitService rateLimitService;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private ProblemStatusRepository problemStatusRepository;
    @Autowired private PracticeVerificationService practiceVerificationService;

    @MockBean private ContentQueryService contentQueryService;
    @MockBean private ExecutionPort executionPort;
    @MockBean private ProgressService progressService;

    private UUID problemId;
    private UUID algoId;
    private PracticeProblemSpec sampleSpec;

    @BeforeEach
    void setup() throws Exception {
        submissionRepository.deleteAll();
        problemStatusRepository.deleteAll();
        rateLimitService.resetLocalCountersForTest();
        featureFlags.getFeatures().put("judging.enabled", true);

        problemId = UUID.randomUUID();
        algoId = UUID.randomUUID();

        sampleSpec =
                new PracticeProblemSpec(
                        problemId,
                        algoId,
                        "binary-search",
                        "binary-search-exact",
                        "Classic Binary Search",
                        "easy",
                        "Find target in sorted array.",
                        "Sorted array nums and target.",
                        "Index or -1.",
                        List.of("0 <= nums.length <= 10^4"),
                        Map.of("python", "def binary_search(nums, target): pass"),
                        Map.of("python", "def binary_search(nums, target): return 0"),
                        1,
                        List.of("Hint 1 text", "Hint 2 text", "Hint 3 text"),
                        List.of(
                                new PracticeProblemSpec.PracticeTestCaseSpec(
                                        UUID.randomUUID(),
                                        "sample-1",
                                        objectMapper.readTree("{\"nums\":[1,3,5],\"target\":3}"),
                                        objectMapper.readTree("1"),
                                        false,
                                        1),
                                new PracticeProblemSpec.PracticeTestCaseSpec(
                                        UUID.randomUUID(),
                                        "hidden-secret",
                                        objectMapper.readTree(
                                                "{\"nums\":["
                                                        + HIDDEN_SENTINEL_INPUT
                                                        + "],\"target\":"
                                                        + HIDDEN_SENTINEL_INPUT
                                                        + "}"),
                                        objectMapper.readTree(HIDDEN_SENTINEL_EXPECTED),
                                        true,
                                        2)));

        given(contentQueryService.getPracticeProblemById(problemId)).willReturn(sampleSpec);
        given(contentQueryService.getPracticeProblemsForAlgorithm("binary-search"))
                .willReturn(List.of(sampleSpec));
        given(contentQueryService.getPracticeProblemIdsForAlgorithm(algoId))
                .willReturn(List.of(problemId));
    }

    @Test
    void rawJsonNeverExposesHiddenTestInputsOrExpectedOutputs() throws Exception {
        given(
                        executionPort.execute(
                                any(ExecutionLanguage.class),
                                any(String.class),
                                any(String.class),
                                any(ExecutionLimits.class)))
                .willAnswer(
                        inv -> {
                            String stdin = inv.getArgument(2);
                            if (stdin.contains(HIDDEN_SENTINEL_INPUT)) {
                                return new ExecutionResult(
                                        ExecutionStatus.OK, "0\n", "", "", 0, 5L);
                            }
                            return new ExecutionResult(ExecutionStatus.OK, "1\n", "", "", 0, 4L);
                        });

        MvcResult detailRes =
                mockMvc.perform(
                                get("/api/v1/practice/problems/" + problemId)
                                        .cookie(
                                                new Cookie(
                                                        "algolevel_anon_id", "anon-secret-check")))
                        .andExpect(status().isOk())
                        .andReturn();
        String detailJson = detailRes.getResponse().getContentAsString();
        assertThat(detailJson).doesNotContain(HIDDEN_SENTINEL_INPUT);
        assertThat(detailJson).doesNotContain(HIDDEN_SENTINEL_EXPECTED);

        String body =
                "{\"language\":\"python\",\"code\":\"def binary_search(nums, target): return 1\","
                        + "\"idempotencyKey\":\"k-secret\"}";
        MvcResult submitRes =
                mockMvc.perform(
                                post("/api/v1/practice/problems/" + problemId + "/submissions")
                                        .cookie(
                                                new Cookie(
                                                        "algolevel_anon_id", "anon-secret-check"))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.verdict").value("WRONG_ANSWER"))
                        .andReturn();
        String submitJson = submitRes.getResponse().getContentAsString();
        assertThat(submitJson).doesNotContain(HIDDEN_SENTINEL_INPUT);
        assertThat(submitJson).doesNotContain(HIDDEN_SENTINEL_EXPECTED);
    }

    @Test
    void returnsJudgeUnavailableWithoutStoringWhenFlagIsOff() throws Exception {
        featureFlags.getFeatures().put("judging.enabled", false);

        String body =
                "{\"language\":\"python\",\"code\":\"def binary_search(nums, target): return 1\","
                        + "\"idempotencyKey\":\"k-off\"}";
        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/submissions")
                                .cookie(new Cookie("algolevel_anon_id", "anon-flag-off"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verdict").value("JUDGE_UNAVAILABLE"));

        assertThat(submissionRepository.count()).isZero();
    }

    @Test
    void enforcesIdempotencyRateLimitAndHintSolutionUnlockRules() throws Exception {
        given(
                        executionPort.execute(
                                any(ExecutionLanguage.class),
                                any(String.class),
                                any(String.class),
                                any(ExecutionLimits.class)))
                .willReturn(new ExecutionResult(ExecutionStatus.OK, "999\n", "", "", 0, 5L));

        String anonId = "anon-rules-1";
        String dupBody =
                "{\"language\":\"python\",\"code\":\"def binary_search(nums, target): return 999\","
                        + "\"idempotencyKey\":\"dup-key\"}";

        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/submissions")
                                .cookie(new Cookie("algolevel_anon_id", anonId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dupBody))
                .andExpect(status().isOk());
        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/submissions")
                                .cookie(new Cookie("algolevel_anon_id", anonId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dupBody))
                .andExpect(status().isOk());

        // Double submit with same idempotencyKey counts once
        assertThat(submissionRepository.count()).isEqualTo(1);

        // Hint 1 open, Hint 2 locked after 1 failure
        mockMvc.perform(
                        get("/api/v1/practice/problems/" + problemId + "/hints/1")
                                .cookie(new Cookie("algolevel_anon_id", anonId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hintText").value("Hint 1 text"));

        mockMvc.perform(
                        get("/api/v1/practice/problems/" + problemId + "/hints/2")
                                .cookie(new Cookie("algolevel_anon_id", anonId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("HINT_LOCKED"));

        // Self-verify failed attempts count toward hint/solution unlock
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(
                            post("/api/v1/practice/problems/" + problemId + "/self-verify")
                                    .cookie(new Cookie("algolevel_anon_id", anonId))
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            "{\"language\":\"python\",\"code\":\"pass\",\"passed\":false,\"idempotencyKey\":\"fail-"
                                                    + i
                                                    + "\"}"))
                    .andExpect(status().isOk());
        }

        // Now 5 total failures -> Hint 2, Hint 3, and Solution unlocked
        mockMvc.perform(
                        get("/api/v1/practice/problems/" + problemId + "/hints/3")
                                .cookie(new Cookie("algolevel_anon_id", anonId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hintText").value("Hint 3 text"));

        mockMvc.perform(
                        get("/api/v1/practice/problems/" + problemId + "/solution")
                                .cookie(new Cookie("algolevel_anon_id", anonId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("binary-search-exact"));

        // Rate limit hits 429 after 10 submits/min
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(
                    post("/api/v1/practice/problems/" + problemId + "/self-verify")
                            .cookie(new Cookie("algolevel_anon_id", anonId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(
                                    "{\"language\":\"python\",\"code\":\"pass\",\"passed\":false,\"idempotencyKey\":\"rl-"
                                            + i
                                            + "\"}"));
        }
        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/self-verify")
                                .cookie(new Cookie("algolevel_anon_id", anonId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"language\":\"python\",\"code\":\"pass\",\"passed\":false,\"idempotencyKey\":\"rl-over\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void selfVerifyDoesNotGrantThreeStarEligibilityUntilServerVerified() throws Exception {
        String anonId = "anon-xp-check";
        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/self-verify")
                                .cookie(new Cookie("algolevel_anon_id", anonId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"language\":\"python\",\"code\":\"def"
                                            + " binary_search(nums, target): return"
                                            + " 1\",\"passed\":true,\"idempotencyKey\":\"sv-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationLevel").value("SELF_VERIFIED"))
                .andExpect(jsonPath("$.data.countsForXp").value(false));

        assertThat(
                        practiceVerificationService.hasServerVerifiedSolve(
                                algoId, new ProgressActor(null, anonId)))
                .isFalse();

        given(
                        executionPort.execute(
                                any(ExecutionLanguage.class),
                                any(String.class),
                                any(String.class),
                                any(ExecutionLimits.class)))
                .willAnswer(
                        inv -> {
                            String stdin = inv.getArgument(2);
                            String out =
                                    stdin.contains(HIDDEN_SENTINEL_INPUT)
                                            ? HIDDEN_SENTINEL_EXPECTED
                                            : "1";
                            return new ExecutionResult(
                                    ExecutionStatus.OK, out + "\n", "", "", 0, 3L);
                        });

        mockMvc.perform(
                        post("/api/v1/practice/problems/" + problemId + "/submissions")
                                .cookie(new Cookie("algolevel_anon_id", anonId))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"language\":\"python\",\"code\":\"def"
                                                + " binary_search(nums, target): return"
                                                + " 1\",\"idempotencyKey\":\"srv-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verdict").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.verificationLevel").value("SERVER_VERIFIED"))
                .andExpect(jsonPath("$.data.countsForXp").value(true));

        assertThat(
                        practiceVerificationService.hasServerVerifiedSolve(
                                algoId, new ProgressActor(null, anonId)))
                .isTrue();
    }
}
