package com.algolevel.execution.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PistonRuntime(
    String language,
    String version,
    List<String> aliases,
    String runtime
) {}

