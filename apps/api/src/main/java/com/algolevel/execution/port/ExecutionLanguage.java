package com.algolevel.execution.port;

import com.algolevel.common.exception.DomainException;
import java.util.Locale;
import org.springframework.http.HttpStatus;

public enum ExecutionLanguage {
    PYTHON("python", "3.10.0", "main.py"),
    JAVA("java", "15.0.2", "Main.java"),
    CPP("cpp", "10.2.0", "main.cpp");

    private final String slug;
    private final String pistonVersion;
    private final String fileName;

    ExecutionLanguage(String slug, String pistonVersion, String fileName) {
        this.slug = slug;
        this.pistonVersion = pistonVersion;
        this.fileName = fileName;
    }

    public String slug() {
        return slug;
    }

    public String pistonVersion() {
        return pistonVersion;
    }

    public String fileName() {
        return fileName;
    }

    public static ExecutionLanguage fromSlug(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException(
                    "Language is required", HttpStatus.BAD_REQUEST, "UNSUPPORTED_LANGUAGE");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (ExecutionLanguage lang : values()) {
            if (lang.slug.equals(normalized)) {
                return lang;
            }
        }
        throw new DomainException(
                "Unsupported language: " + raw + ". Allowed: python, java, cpp",
                HttpStatus.BAD_REQUEST,
                "UNSUPPORTED_LANGUAGE");
    }
}
