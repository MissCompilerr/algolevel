package com.algolevel.execution.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PistonExecuteResponse(
    String language,
    String version,
    PistonStageResult run,
    PistonStageResult compile
) {
    public boolean isSuccess() {
        return run != null && run.isSuccess();
    }
}

