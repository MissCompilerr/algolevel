package com.algolevel.user.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record UserSummary(
        UUID id,
        String email,
        String username,
        boolean emailVerified,
        boolean active,
        Set<String> roles,
        Instant createdAt) {}
