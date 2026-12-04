package com.algolevel.common.security;

import com.algolevel.common.exception.DomainException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class ProgressActorResolver {

    public static final String ANON_COOKIE_NAME = "algolevel_anon_id";
    public static final String ANON_HEADER_NAME = "X-Anon-Id";

    public ProgressActor resolveOptional(
            Authentication authentication, HttpServletRequest request) {
        UUID userId = null;
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UUID uid) {
            userId = uid;
        }
        String anonId = extractAnonId(request);
        return new ProgressActor(userId, anonId);
    }

    public ProgressActor resolveRequired(
            Authentication authentication, HttpServletRequest request) {
        ProgressActor actor = resolveOptional(authentication, request);
        if (!actor.isPresent()) {
            throw new DomainException(
                    "Authentication or guest session (algolevel_anon_id) is required",
                    HttpStatus.UNAUTHORIZED,
                    "PROGRESS_ACTOR_REQUIRED");
        }
        return actor;
    }

    private String extractAnonId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String header = request.getHeader(ANON_HEADER_NAME);
        if (header != null && !header.isBlank()) {
            return header.trim();
        }
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (ANON_COOKIE_NAME.equals(cookie.getName())
                        && cookie.getValue() != null
                        && !cookie.getValue().isBlank()) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }
}
