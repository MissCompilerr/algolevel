package com.algolevel.auth.dto;

import com.algolevel.user.dto.UserSummary;

public record AuthTokenResponse(
        String accessToken, String tokenType, long expiresInSeconds, UserSummary user) {
    public static AuthTokenResponse bearer(
            String accessToken, long expiresInSeconds, UserSummary user) {
        return new AuthTokenResponse(accessToken, "Bearer", expiresInSeconds, user);
    }
}
