package com.algolevel.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 3, max = 32, message = "Username must be 3-32 characters")
                @Pattern(
                        regexp = "^[a-zA-Z0-9_]+$",
                        message = "Username may only contain letters, numbers, and underscores")
                String username,
        @Size(max = 64, message = "Display name must be at most 64 characters") String displayName,
        @Pattern(
                        regexp = "^(python|java|cpp)$",
                        message = "Preferred language must be python, java, or cpp")
                String preferredLanguage) {}
