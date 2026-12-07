package com.algolevel.execution.adapter;

import com.algolevel.common.exception.DomainException;
import com.algolevel.execution.client.PistonClient;
import com.algolevel.execution.dto.PistonExecuteRequest;
import com.algolevel.execution.dto.PistonExecuteResponse;
import com.algolevel.execution.dto.PistonFile;
import com.algolevel.execution.dto.PistonStageResult;
import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionPort;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;
import java.util.List;

public class PistonAdapter implements ExecutionPort {

    private final PistonClient pistonClient;

    public PistonAdapter(PistonClient pistonClient) {
        this.pistonClient = pistonClient;
    }

    @Override
    public ExecutionResult execute(
            ExecutionLanguage language, String source, String stdin, ExecutionLimits limits) {
        ExecutionLimits effectiveLimits = limits != null ? limits : ExecutionLimits.defaults();
        PistonExecuteRequest request =
                new PistonExecuteRequest(
                        language.slug(),
                        language.pistonVersion(),
                        List.of(new PistonFile(source)),
                        stdin != null ? stdin : "",
                        null,
                        effectiveLimits.runTimeoutMs(),
                        effectiveLimits.compileTimeoutMs());

        long startNs = System.nanoTime();
        try {
            PistonExecuteResponse response = pistonClient.execute(request);
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            return mapResponse(response, effectiveLimits.maxOutputBytes(), elapsedMs);
        } catch (DomainException ex) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            return new ExecutionResult(
                    ExecutionStatus.UNAVAILABLE, "", ex.getMessage(), "", -1, elapsedMs);
        }
    }

    private static ExecutionResult mapResponse(
            PistonExecuteResponse response, int maxOutputBytes, long elapsedMs) {
        if (response == null) {
            return new ExecutionResult(
                    ExecutionStatus.UNAVAILABLE,
                    "",
                    "Empty response from Piston",
                    "",
                    -1,
                    elapsedMs);
        }
        PistonStageResult compile = response.compile();
        if (compile != null && !compile.isSuccess()) {
            String compileOut =
                    truncate(
                            nonEmpty(compile.stderr(), compile.output(), compile.stdout()),
                            maxOutputBytes);
            int code = compile.code() != null ? compile.code() : 1;
            return new ExecutionResult(
                    ExecutionStatus.COMPILE_ERROR, "", "", compileOut, code, elapsedMs);
        }

        PistonStageResult run = response.run();
        if (run == null) {
            return new ExecutionResult(
                    ExecutionStatus.UNAVAILABLE, "", "Missing run stage", "", -1, elapsedMs);
        }

        String stdout = truncate(safe(run.stdout()), maxOutputBytes);
        String stderr = truncate(safe(run.stderr()), maxOutputBytes);
        int exitCode = run.code() != null ? run.code() : -1;

        if ("SIGKILL".equalsIgnoreCase(run.signal())
                || "SIGTERM".equalsIgnoreCase(run.signal())
                || (run.code() == null && run.signal() != null)) {
            return new ExecutionResult(
                    ExecutionStatus.TIME_LIMIT, stdout, stderr, "", exitCode, elapsedMs);
        }
        if (exitCode != 0) {
            return new ExecutionResult(
                    ExecutionStatus.RUNTIME_ERROR, stdout, stderr, "", exitCode, elapsedMs);
        }
        return new ExecutionResult(ExecutionStatus.OK, stdout, stderr, "", 0, elapsedMs);
    }

    private static String safe(String val) {
        return val != null ? val : "";
    }

    private static String nonEmpty(String a, String b, String c) {
        if (a != null && !a.isBlank()) return a;
        if (b != null && !b.isBlank()) return b;
        return c != null ? c : "";
    }

    private static String truncate(String s, int maxBytes) {
        if (s.length() <= maxBytes) {
            return s;
        }
        return s.substring(0, maxBytes);
    }
}
