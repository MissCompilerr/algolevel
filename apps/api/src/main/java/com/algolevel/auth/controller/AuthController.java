package com.algolevel.auth.controller;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.auth.dto.AuthTokenResponse;
import com.algolevel.auth.dto.LoginRequest;
import com.algolevel.auth.dto.MessageResponse;
import com.algolevel.auth.dto.RegisterRequest;
import com.algolevel.auth.dto.ResendVerificationRequest;
import com.algolevel.auth.dto.VerifyEmailRequest;
import com.algolevel.auth.service.AuthService;
import com.algolevel.auth.service.JwtService;
import com.algolevel.common.dto.ApiResponse;
import com.algolevel.common.exception.DomainException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, login, token rotation, and verification")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final AuthProperties authProperties;

    public AuthController(
            AuthService authService, JwtService jwtService, AuthProperties authProperties) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.authProperties = authProperties;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new student account")
    public ResponseEntity<ApiResponse<MessageResponse>> register(
            @Valid @RequestBody RegisterRequest request) {
        MessageResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok(response));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate and issue access + refresh tokens")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        AuthService.LoginResult result =
                authService.login(
                        request,
                        httpRequest.getHeader(HttpHeaders.USER_AGENT),
                        httpRequest.getRemoteAddr());
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        buildRefreshCookie(result.rawRefreshToken()).toString())
                .body(ApiResponse.ok(result.response()));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate refresh token and issue a fresh access token")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(HttpServletRequest httpRequest) {
        String rawRefreshToken = extractRefreshCookie(httpRequest);
        AuthService.LoginResult result =
                authService.refresh(
                        rawRefreshToken,
                        httpRequest.getHeader(HttpHeaders.USER_AGENT),
                        httpRequest.getRemoteAddr());
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        buildRefreshCookie(result.rawRefreshToken()).toString())
                .body(ApiResponse.ok(result.response()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke current refresh token and clear session cookie")
    public ResponseEntity<ApiResponse<MessageResponse>> logout(HttpServletRequest httpRequest) {
        authService.logout(extractRefreshCookie(httpRequest));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(ApiResponse.ok(new MessageResponse("Logged out successfully.")));
    }

    @PostMapping("/logout-all")
    @Operation(summary = "Revoke all active refresh token sessions for the current user")
    public ResponseEntity<ApiResponse<MessageResponse>> logoutAll(
            Authentication authentication, HttpServletRequest httpRequest) {
        UUID userId = resolveAuthenticatedUserId(authentication, httpRequest);
        authService.logoutAll(userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .body(ApiResponse.ok(new MessageResponse("All sessions revoked.")));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Verify user email address with a single-use token")
    public ResponseEntity<ApiResponse<MessageResponse>> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.verifyEmail(request.token())));
    }

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend email verification link with cooldown")
    public ResponseEntity<ApiResponse<MessageResponse>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.ok(authService.resendVerification(request.email())));
    }

    private UUID resolveAuthenticatedUserId(
            Authentication authentication, HttpServletRequest request) {
        if (authentication != null && authentication.getPrincipal() instanceof UUID uuid) {
            return uuid;
        }
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return jwtService.parseAccessToken(authHeader.substring(7)).userId();
        }
        throw new DomainException(
                "Authentication is required", HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String cookieName = authProperties.getCookie().getRefreshCookieName();
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private ResponseCookie buildRefreshCookie(String rawToken) {
        AuthProperties.Cookie cfg = authProperties.getCookie();
        ResponseCookie.ResponseCookieBuilder builder =
                ResponseCookie.from(cfg.getRefreshCookieName(), rawToken)
                        .httpOnly(true)
                        .secure(cfg.isSecure())
                        .sameSite(cfg.getSameSite())
                        .path("/api/v1/auth")
                        .maxAge(Duration.ofDays(authProperties.getJwt().getRefreshTokenTtlDays()));
        if (cfg.getDomain() != null && !cfg.getDomain().isBlank()) {
            builder.domain(cfg.getDomain());
        }
        return builder.build();
    }

    private ResponseCookie clearRefreshCookie() {
        AuthProperties.Cookie cfg = authProperties.getCookie();
        ResponseCookie.ResponseCookieBuilder builder =
                ResponseCookie.from(cfg.getRefreshCookieName(), "")
                        .httpOnly(true)
                        .secure(cfg.isSecure())
                        .sameSite(cfg.getSameSite())
                        .path("/api/v1/auth")
                        .maxAge(0);
        if (cfg.getDomain() != null && !cfg.getDomain().isBlank()) {
            builder.domain(cfg.getDomain());
        }
        return builder.build();
    }
}
