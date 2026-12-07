package com.algolevel.execution.adapter;

import com.algolevel.execution.port.ExecutionLanguage;
import com.algolevel.execution.port.ExecutionLimits;
import com.algolevel.execution.port.ExecutionPort;
import com.algolevel.execution.port.ExecutionResult;
import com.algolevel.execution.port.ExecutionStatus;

public class NoopAdapter implements ExecutionPort {

    @Override
    public ExecutionResult execute(
            ExecutionLanguage language, String source, String stdin, ExecutionLimits limits) {
        return new ExecutionResult(
                ExecutionStatus.UNAVAILABLE,
                "",
                "Judging is disabled in this environment",
                "",
                -1,
                0L);
    }
}
