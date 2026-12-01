package com.algolevel.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.auth.service.JwtService;
import com.algolevel.auth.service.RateLimitService;
import com.algolevel.user.dto.UserAuthSnapshot;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSecurityTest {

    @TestConfiguration
    static class TestAdminEndpointConfig {
        @RestController
        static class TestAdminController {
            @GetMapping("/api/v1/test-admin-only")
            @PreAuthorize("hasRole('ADMIN')")
            public String adminOnly() {
                return "ok";
            }
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RateLimitService rateLimitService;
    @Autowired private AuthProperties authProperties;
    @Autowired private JwtService jwtService;

    @MockBean private JavaMailSender mailSender;

    private final List<SimpleMailMessage> sentEmails = new ArrayList<>();

    @BeforeEach
    void setup() {
        sentEmails.clear();
        rateLimitService.resetLocalCountersForTest();
        doAnswer(
                        inv -> {
                            sentEmails.add(inv.getArgument(0));
                            return null;
                        })
                .when(mailSender)
                .send(any(SimpleMailMessage.class));
    }

    @AfterEach
    void cleanup() {
        rateLimitService.resetLocalCountersForTest();
    }

    @Test
    void unauthenticatedAndTamperedBearerTokenReturn401ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(
                        get("/api/v1/users/me")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    void expiredJwtTokenReturns401() throws Exception {
        AuthProperties expiredProps = new AuthProperties();
        expiredProps.setJwt(new AuthProperties.Jwt());
        expiredProps.getJwt().setSecret(authProperties.getJwt().getSecret());
        expiredProps.getJwt().setIssuer(authProperties.getJwt().getIssuer());
        expiredProps.getJwt().setAccessTokenTtlMinutes(-5);
        JwtService expiredJwtService = new JwtService(expiredProps);

        String expiredToken =
                expiredJwtService.issueAccessToken(
                        new UserAuthSnapshot(
                                UUID.randomUUID(),
                                "exp@example.com",
                                "exp_user",
                                "hash",
                                true,
                                true,
                                0,
                                null,
                                Set.of("STUDENT"),
                                Instant.now()));

        mockMvc.perform(
                        get("/api/v1/users/me")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateRegistrationDoesNotLeakAccountExistence() throws Exception {
        String body = "{\"email\":\"dupe@example.com\",\"password\":\"StrongPass99!\"}";
        MvcResult first =
                mockMvc.perform(
                                post("/api/v1/auth/register")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isAccepted())
                        .andReturn();
        MvcResult second =
                mockMvc.perform(
                                post("/api/v1/auth/register")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isAccepted())
                        .andReturn();

        JsonNode msg1 =
                objectMapper.readTree(first.getResponse().getContentAsString()).path("data");
        JsonNode msg2 =
                objectMapper.readTree(second.getResponse().getContentAsString()).path("data");
        assertThat(msg1.path("message").asText()).isEqualTo(msg2.path("message").asText());
        assertThat(sentEmails).hasSize(1);
    }

    @Test
    void missingCsrfOnRefreshReturns403AndReusedRefreshTokenRevokesFamily() throws Exception {
        String email = "family_test@example.com";
        String password = "StrongPass99!";

        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"email":"%s","password":"%s"}
                                        """
                                                .formatted(email, password)))
                .andExpect(status().isAccepted());

        String text = sentEmails.get(0).getText();
        String verifyToken = text.substring(text.indexOf("token=") + 6).split("\\R")[0].trim();

        mockMvc.perform(
                        post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"token\":\"" + verifyToken + "\"}"))
                .andExpect(status().isOk());

        MvcResult loginResult =
                mockMvc.perform(
                                post("/api/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"email":"%s","password":"%s"}
                                                """
                                                        .formatted(email, password)))
                        .andExpect(status().isOk())
                        .andReturn();

        Cookie cookie1 = loginResult.getResponse().getCookie("algolevel_refresh");
        assertThat(cookie1).isNotNull();

        // Missing CSRF header -> 403 Forbidden
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(cookie1))
                .andExpect(status().isForbidden());

        // Fetch CSRF token
        MvcResult csrfResult =
                mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        // Valid refresh rotates cookie1 -> cookie2
        MvcResult refresh1 =
                mockMvc.perform(
                                post("/api/v1/auth/refresh")
                                        .cookie(cookie1, xsrfCookie)
                                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                        .andExpect(status().isOk())
                        .andReturn();
        Cookie cookie2 = refresh1.getResponse().getCookie("algolevel_refresh");
        assertThat(cookie2).isNotNull();
        assertThat(cookie2.getValue()).isNotEqualTo(cookie1.getValue());

        // Reuse of old cookie1 -> 401 REFRESH_TOKEN_REUSED and revokes family
        mockMvc.perform(
                        post("/api/v1/auth/refresh")
                                .cookie(cookie1, xsrfCookie)
                                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("REFRESH_TOKEN_REUSED"));

        // Subsequent use of cookie2 must ALSO fail because the entire family was revoked
        mockMvc.perform(
                        post("/api/v1/auth/refresh")
                                .cookie(cookie2, xsrfCookie)
                                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongRoleReturns403ProblemDetail() throws Exception {
        String studentToken =
                jwtService.issueAccessToken(
                        new UserAuthSnapshot(
                                UUID.randomUUID(),
                                "student@example.com",
                                "student_user",
                                "hash",
                                true,
                                true,
                                0,
                                null,
                                Set.of("STUDENT"),
                                Instant.now()));

        mockMvc.perform(
                        get("/api/v1/test-admin-only")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void loginRateLimitExceededReturns429() throws Exception {
        for (int i = 0; i < 20; i++) {
            mockMvc.perform(
                            post("/api/v1/auth/login")
                                    .with(
                                            req -> {
                                                req.setRemoteAddr("198.51.100.77");
                                                return req;
                                            })
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            "{\"email\":\"rl"
                                                    + i
                                                    + "@example.com\",\"password\":\"WrongPass1!\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(
                        post("/api/v1/auth/login")
                                .with(
                                        req -> {
                                            req.setRemoteAddr("198.51.100.77");
                                            return req;
                                        })
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"email\":\"rl99@example.com\",\"password\":\"WrongPass1!\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"));
    }
}
