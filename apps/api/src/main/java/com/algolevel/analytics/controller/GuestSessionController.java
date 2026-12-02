package com.algolevel.analytics.controller;

import com.algolevel.analytics.dto.GuestSessionResponse;
import com.algolevel.analytics.service.AnalyticsEventService;
import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.util.UuidV7Generator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/guest")
@Tag(name = "Guest Session", description = "Anonymous guest trial session and event attribution")
public class GuestSessionController {

    public static final String ANON_COOKIE_NAME = "algolevel_anon_id";

    private final AnalyticsEventService analyticsEventService;
    private final boolean cookieSecure;

    public GuestSessionController(
            AnalyticsEventService analyticsEventService,
            @Value("${app.auth.cookie.secure:false}") boolean cookieSecure) {
        this.analyticsEventService = analyticsEventService;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/session")
    @Operation(summary = "Initialize or resume an anonymous guest session cookie")
    public ResponseEntity<ApiResponse<GuestSessionResponse>> startOrResumeSession(
            HttpServletRequest request) {
        UUID anonId = extractAnonId(request);
        boolean created = false;
        if (anonId == null) {
            anonId = UuidV7Generator.next();
            created = true;
            analyticsEventService.recordEvent(null, anonId, "guest_session_started", "{}");
        }

        ResponseCookie cookie =
                ResponseCookie.from(ANON_COOKIE_NAME, anonId.toString())
                        .httpOnly(true)
                        .secure(cookieSecure)
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(Duration.ofDays(30))
                        .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.ok(new GuestSessionResponse(anonId, created)));
    }

    private UUID extractAnonId(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (ANON_COOKIE_NAME.equals(c.getName())) {
                try {
                    return UUID.fromString(c.getValue());
                } catch (IllegalArgumentException ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
