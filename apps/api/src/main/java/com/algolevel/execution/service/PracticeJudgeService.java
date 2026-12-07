package com.algolevel.execution.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PracticeJudgeService {

    private final ExecutionProtection executionProtection;

    public PracticeJudgeService(ExecutionProtection executionProtection) {
        this.executionProtection = executionProtection;
    }

    public JudgeRunResult judge(
            String problemSlug,
            ExecutionLanguage language,
            String userSource,
            List<JudgeTestCase> testCases,
            ExecutionLimits limits) {
        return judge(problemSlug, language, userSource, testCases, limits, null);
    }

    public JudgeRunResult judge(
            String problemSlug,
            ExecutionLanguage language,
            String userSource,
            List<JudgeTestCase> testCases,
            ExecutionLimits limits,
            BiPredicate<String, String> customChecker) {
        ExecutionLimits effectiveLimits = limits != null ? limits : ExecutionLimits.defaults();
        if (userSource == null || userSource.isBlank()) {
            throw new DomainException(
                    "Code must not be empty", HttpStatus.BAD_REQUEST, "CODE_EMPTY");
        }
        int byteLen = userSource.getBytes(StandardCharsets.UTF_8).length;
        if (byteLen > effectiveLimits.maxCodeBytes()) {
            throw new DomainException(
                    "Code exceeds maximum size of " + effectiveLimits.maxCodeBytes() + " bytes",
                    HttpStatus.BAD_REQUEST,
                    "CODE_TOO_LARGE");
        }

        String wrappedSource = PracticeHarnessBuilder.wrap(problemSlug, language, userSource);
        List<TestVerdictItem> results = new ArrayList<>(testCases.size());
        SubmissionVerdict overall = SubmissionVerdict.ACCEPTED;
        long totalRuntimeMs = 0L;
        int passed = 0;
        String compileOrErrorDetail = null;
        SampleFailureDetail firstFailingSample = null;

        for (int i = 0; i < testCases.size(); i++) {
            JudgeTestCase tc = testCases.get(i);
            ExecutionResult exec =
                    executionProtection.executeGuarded(
                            language, wrappedSource, tc.stdin(), effectiveLimits);
            totalRuntimeMs += exec.runtimeMs();

            SubmissionVerdict testVerdict = mapExecutionToVerdict(exec, tc.expectedOutput(), customChecker);
            results.add(new TestVerdictItem(i, tc.isSample(), testVerdict, exec.runtimeMs()));

            if (testVerdict == SubmissionVerdict.ACCEPTED) {
                passed++;
                continue;
            }

            if (overall == SubmissionVerdict.ACCEPTED) {
                overall = testVerdict;
            }

            if (testVerdict == SubmissionVerdict.COMPILE_ERROR) {
                compileOrErrorDetail = exec.compileOutput();
                overall = SubmissionVerdict.COMPILE_ERROR;
                break;
            }
            if (testVerdict == SubmissionVerdict.JUDGE_UNAVAILABLE) {
                compileOrErrorDetail = exec.stderr();
                overall = SubmissionVerdict.JUDGE_UNAVAILABLE;
                break;
            }

            if (tc.isSample() && firstFailingSample == null) {
                String actual =
                        testVerdict == SubmissionVerdict.WRONG_ANSWER
                                ? trimOutput(exec.stdout())
                                : trimOutput(exec.stderr());
                firstFailingSample =
                        new SampleFailureDetail(
                                tc.label(), tc.stdin(), trimOutput(tc.expectedOutput()), actual);
            }
        }

        return new JudgeRunResult(
                overall,
                totalRuntimeMs,
                passed,
                testCases.size(),
                compileOrErrorDetail,
                firstFailingSample,
                results);
    }

    private static SubmissionVerdict mapExecutionToVerdict(
            ExecutionResult exec,
            String expectedOutput,
            BiPredicate<String, String> customChecker) {
        return switch (exec.status()) {
            case COMPILE_ERROR -> SubmissionVerdict.COMPILE_ERROR;
            case TIME_LIMIT -> SubmissionVerdict.TIME_LIMIT;
            case RUNTIME_ERROR -> SubmissionVerdict.RUNTIME_ERROR;
            case UNAVAILABLE -> SubmissionVerdict.JUDGE_UNAVAILABLE;
            case OK -> {
                String actual = trimOutput(exec.stdout());
                String expected = trimOutput(expectedOutput);
                boolean matched =
                        customChecker != null
                                ? customChecker.test(actual, expected)
                                : actual.equals(expected);
                yield matched ? SubmissionVerdict.ACCEPTED : SubmissionVerdict.WRONG_ANSWER;
            }
        };
    }

    private static String trimOutput(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\r\n", "\n").trim();
    }

    public record JudgeTestCase(
            String label, String stdin, String expectedOutput, boolean isSample) {}

    public record TestVerdictItem(
            int testIndex, boolean isSample, SubmissionVerdict verdict, long runtimeMs) {}

    public record SampleFailureDetail(
            String label, String input, String expectedOutput, String actualOutput) {}

    public record JudgeRunResult(
            SubmissionVerdict verdict,
            long totalRuntimeMs,
            int passedCount,
            int totalCount,
            String errorDetail,
            SampleFailureDetail firstFailingSample,
            List<TestVerdictItem> testResults) {}
}
