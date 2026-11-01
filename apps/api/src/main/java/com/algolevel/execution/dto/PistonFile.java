package com.algolevel.execution.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PistonFile(
    String name,
    String content,
    String encoding
) {
    public PistonFile(String content) {
        this(null, content, null);
    }

    public PistonFile(String name, String content) {
        this(name, content, null);
    }
}

