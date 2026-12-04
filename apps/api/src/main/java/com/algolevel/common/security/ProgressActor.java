package com.algolevel.common.security;

import java.util.UUID;

public record ProgressActor(UUID userId, String anonymousId) {

    public boolean isAuthenticated() {
        return userId != null;
    }

    public boolean isGuest() {
        return userId == null && anonymousId != null && !anonymousId.isBlank();
    }

    public boolean isPresent() {
        return isAuthenticated() || isGuest();
    }
}
