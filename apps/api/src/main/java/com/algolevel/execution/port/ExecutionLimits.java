package com.algolevel.execution.port;

public record ExecutionLimits(
        int runTimeoutMs,
        int compileTimeoutMs,
        long memoryLimitBytes,
        int maxOutputBytes,
        int maxCodeBytes) {

    public static final int DEFAULT_RUN_TIMEOUT_MS = 3_000;
    public static final int DEFAULT_COMPILE_TIMEOUT_MS = 10_000;
    public static final long DEFAULT_MEMORY_LIMIT_BYTES = 128L * 1024 * 1024;
    public static final int DEFAULT_MAX_OUTPUT_BYTES = 65_536;
    public static final int DEFAULT_MAX_CODE_BYTES = 65_536;

    public static ExecutionLimits defaults() {
        return new ExecutionLimits(
                DEFAULT_RUN_TIMEOUT_MS,
                DEFAULT_COMPILE_TIMEOUT_MS,
                DEFAULT_MEMORY_LIMIT_BYTES,
                DEFAULT_MAX_OUTPUT_BYTES,
                DEFAULT_MAX_CODE_BYTES);
    }
}
