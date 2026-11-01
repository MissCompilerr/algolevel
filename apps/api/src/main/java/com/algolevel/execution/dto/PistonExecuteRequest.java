package com.algolevel.execution.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PistonExecuteRequest(
    String language,
    String version,
    List<PistonFile> files,
    String stdin,
    List<String> args,
    @JsonProperty("run_timeout")
    Integer runTimeout,
    @JsonProperty("compile_timeout")
    Integer compileTimeout
) {
    public static PistonExecuteRequest of(String language, String version, String code) {
        return new PistonExecuteRequest(
            language,
            version,
            List.of(new PistonFile(code)),
            null,
            null,
            null,
            null
        );
    }
}

