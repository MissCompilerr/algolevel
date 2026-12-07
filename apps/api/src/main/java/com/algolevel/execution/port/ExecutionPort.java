package com.algolevel.execution.port;

public interface ExecutionPort {

    ExecutionResult execute(
            ExecutionLanguage language, String source, String stdin, ExecutionLimits limits);
}
