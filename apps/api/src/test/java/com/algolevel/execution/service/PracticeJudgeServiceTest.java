package com.algolevel.execution.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.algolevel.common.exception.DomainException;
import com.algolevel.execution.adapter.NoopAdapter;
import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionPort;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PracticeJudgeServiceTest {

    private static final List<PracticeJudgeService.JudgeTestCase> TWO_CASES =
            List.of(
                    new PracticeJudgeService.JudgeTestCase("sample-1", "1 9\n9\n", "0", true),
                    new PracticeJudgeService.JudgeTestCase("hidden-1", "1 5\n9\n", "-1", false));

    @Test
    void mapsAcceptedAndWrongAnswerWithSampleFailureOnly() {
        ExecutionPort fakePort =
                (lang, src, stdin, limits) -> {
                    if (stdin.contains("1 9")) {
                        return new ExecutionResult(ExecutionStatus.OK, "99\n", "", "", 0, 5L);
                    }
                    return new ExecutionResult(ExecutionStatus.OK, "-1\n", "", "", 0, 4L);
                };
        PracticeJudgeService service = new PracticeJudgeService(new ExecutionProtection(fakePort));

        PracticeJudgeService.JudgeRunResult res =
                service.judge(
                        "binary-search-exact",
                        ExecutionLanguage.PYTHON,
                        "def binary_search(nums, target): return 0",
                        TWO_CASES,
                        ExecutionLimits.defaults());

        assertThat(res.verdict()).isEqualTo(SubmissionVerdict.WRONG_ANSWER);
        assertThat(res.passedCount()).isEqualTo(1);
        assertThat(res.firstFailingSample()).isNotNull();
        assertThat(res.firstFailingSample().expectedOutput()).isEqualTo("0");
        assertThat(res.firstFailingSample().actualOutput()).isEqualTo("99");

        // All pass -> ACCEPTED
        ExecutionPort passingPort =
                (lang, src, stdin, limits) ->
                        new ExecutionResult(
                                ExecutionStatus.OK,
                                stdin.contains("1 9") ? "0\n" : "-1\n",
                                "",
                                "",
                                0,
                                3L);
        PracticeJudgeService passingService =
                new PracticeJudgeService(new ExecutionProtection(passingPort));
        PracticeJudgeService.JudgeRunResult accepted =
                passingService.judge(
                        "binary-search-exact",
                        ExecutionLanguage.PYTHON,
                        "def binary_search(nums, target): return 0",
                        TWO_CASES,
                        ExecutionLimits.defaults());
        assertThat(accepted.verdict()).isEqualTo(SubmissionVerdict.ACCEPTED);
        assertThat(accepted.passedCount()).isEqualTo(2);
        assertThat(accepted.firstFailingSample()).isNull();
    }

    @Test
    void stopsImmediatelyOnCompileErrorAndMapsRuntimeAndTimeLimit() {
        AtomicInteger calls = new AtomicInteger();
        ExecutionPort compileFailPort =
                (lang, src, stdin, limits) -> {
                    calls.incrementAndGet();
                    return new ExecutionResult(
                            ExecutionStatus.COMPILE_ERROR, "", "", "error: missing ;", 1, 10L);
                };
        PracticeJudgeService compileSvc =
                new PracticeJudgeService(new ExecutionProtection(compileFailPort));
        PracticeJudgeService.JudgeRunResult ce =
                compileSvc.judge(
                        "binary-search-exact",
                        ExecutionLanguage.CPP,
                        "int binarySearch(){}",
                        TWO_CASES,
                        ExecutionLimits.defaults());
        assertThat(ce.verdict()).isEqualTo(SubmissionVerdict.COMPILE_ERROR);
        assertThat(calls.get()).isEqualTo(1);
        assertThat(ce.errorDetail()).contains("missing ;");

        ExecutionPort tlePort =
                (lang, src, stdin, limits) ->
                        new ExecutionResult(
                                ExecutionStatus.TIME_LIMIT, "", "Killed", "", -1, 3000L);
        PracticeJudgeService tleSvc = new PracticeJudgeService(new ExecutionProtection(tlePort));
        assertThat(
                        tleSvc.judge(
                                        "binary-search-exact",
                                        ExecutionLanguage.PYTHON,
                                        "while True: pass",
                                        TWO_CASES,
                                        ExecutionLimits.defaults())
                                .verdict())
                .isEqualTo(SubmissionVerdict.TIME_LIMIT);

        ExecutionPort rePort =
                (lang, src, stdin, limits) ->
                        new ExecutionResult(
                                ExecutionStatus.RUNTIME_ERROR, "", "IndexError", "", 1, 4L);
        PracticeJudgeService reSvc = new PracticeJudgeService(new ExecutionProtection(rePort));
        assertThat(
                        reSvc.judge(
                                        "binary-search-exact",
                                        ExecutionLanguage.PYTHON,
                                        "raise Exception()",
                                        TWO_CASES,
                                        ExecutionLimits.defaults())
                                .verdict())
                .isEqualTo(SubmissionVerdict.RUNTIME_ERROR);
    }

    @Test
    void noopAdapterAndCircuitBreakerReturnJudgeUnavailable() {
        PracticeJudgeService noopSvc =
                new PracticeJudgeService(new ExecutionProtection(new NoopAdapter()));
        PracticeJudgeService.JudgeRunResult noopRes =
                noopSvc.judge(
                        "binary-search-exact",
                        ExecutionLanguage.PYTHON,
                        "def binary_search(nums, target): return -1",
                        TWO_CASES,
                        ExecutionLimits.defaults());
        assertThat(noopRes.verdict()).isEqualTo(SubmissionVerdict.JUDGE_UNAVAILABLE);

        AtomicInteger portCalls = new AtomicInteger();
        ExecutionPort downPort =
                (lang, src, stdin, limits) -> {
                    portCalls.incrementAndGet();
                    return new ExecutionResult(ExecutionStatus.UNAVAILABLE, "", "down", "", -1, 0L);
                };
        ExecutionProtection protection =
                new ExecutionProtection(
                        downPort,
                        4,
                        3,
                        Duration.ofSeconds(30),
                        Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"), ZoneOffset.UTC));

        for (int i = 0; i < 3; i++) {
            assertThat(
                            protection
                                    .executeGuarded(
                                            ExecutionLanguage.PYTHON,
                                            "x",
                                            "",
                                            ExecutionLimits.defaults())
                                    .status())
                    .isEqualTo(ExecutionStatus.UNAVAILABLE);
        }
        assertThat(protection.isCircuitOpen()).isTrue();
        // Subsequent call must short-circuit without calling downPort
        protection.executeGuarded(ExecutionLanguage.PYTHON, "x", "", ExecutionLimits.defaults());
        assertThat(portCalls.get()).isEqualTo(3);
    }

    @Test
    void enforcesCodeSizeCapAndLanguageAllowlist() {
        PracticeJudgeService svc =
                new PracticeJudgeService(new ExecutionProtection(new NoopAdapter()));
        assertThatThrownBy(() -> ExecutionLanguage.fromSlug("ruby"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Unsupported language");

        assertThatThrownBy(
                        () ->
                                svc.judge(
                                        "binary-search-exact",
                                        ExecutionLanguage.PYTHON,
                                        "a".repeat(65_537),
                                        TWO_CASES,
                                        ExecutionLimits.defaults()))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("maximum size");
    }
}
