package com.algolevel.user.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Internal cross-module auth view of a user; never serialized directly to HTTP responses. */
public record UserAuthSnapshot(
        UUID id,
        String email,
        String username,
        String passwordHash,
        boolean emailVerified,
        boolean active,
        int failedLoginAttempts,
        Instant lockedUntil,
        Set<String> roles,
        Instant createdAt) {

    public UserSummary toSummary() {
        return new UserSummary(id, email, username, emailVerified, active, roles, createdAt);
    }
}
