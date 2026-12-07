package com.algolevel.execution.port;

public record ExecutionResult(
        ExecutionStatus status,
        String stdout,
        String stderr,
        String compileOutput,
        int exitCode,
        long runtimeMs) {}
