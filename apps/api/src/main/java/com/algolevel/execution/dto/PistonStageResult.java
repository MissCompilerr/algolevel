package com.algolevel.execution.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PistonStageResult(
    String stdout,
    String stderr,
    String output,
    Integer code,
    String signal
) {
    public boolean isSuccess() {
        return code != null && code == 0;
    }
}

