package com.algolevel.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email is required")
                @Email(message = "Email must be valid")
                @Size(max = 320, message = "Email must be at most 320 characters")
                String email,
        @NotBlank(message = "Password is required")
                @Size(min = 10, max = 128, message = "Password must be 10-128 characters")
                String password,
        @Size(min = 3, max = 32, message = "Username must be 3-32 characters")
                @Pattern(
                        regexp = "^[a-zA-Z0-9_]+$",
                        message = "Username may only contain letters, numbers, and underscores")
                String username) {}
