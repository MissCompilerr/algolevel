package com.algolevel.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("integration")
@Testcontainers(disabledWithoutDocker = true)
class AuthFlowIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("algolevel_it")
                    .withUsername("algolevel")
                    .withPassword("algolevel_it");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @MockBean private JavaMailSender mailSender;

    private final List<SimpleMailMessage> sentEmails = new ArrayList<>();

    @BeforeEach
    void captureMail() {
        sentEmails.clear();
        doAnswer(
                        inv -> {
                            sentEmails.add(inv.getArgument(0));
                            return null;
                        })
                .when(mailSender)
                .send(any(SimpleMailMessage.class));
    }

    @Test
    void fullRegisterVerifyLoginRefreshEditUsernameAndResetPasswordFlow() throws Exception {
        String email = "it_student@example.com";
        String password = "StrongPassword1!";

        // 1. Register
        mockMvc.perform(
                        post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"email":"%s","password":"%s"}
                                        """
                                                .formatted(email, password)))
                .andExpect(status().isAccepted());

        assertThat(sentEmails).hasSize(1);
        String verifyToken = extractTokenFromEmail(sentEmails.get(0).getText(), "token=");

        // 2. Verify email
        mockMvc.perform(
                        post("/api/v1/auth/verify-email")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"token\":\"" + verifyToken + "\"}"))
                .andExpect(status().isOk());

        // 3. Login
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

        Cookie refreshCookie = loginResult.getResponse().getCookie("algolevel_refresh");
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.isHttpOnly()).isTrue();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.path("data").path("accessToken").asText();
        assertThat(accessToken).isNotBlank();

        // 4. Edit username via PATCH /api/v1/users/me
        mockMvc.perform(
                        patch("/api/v1/users/me")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"username\":\"it_coder_99\"}"))
                .andExpect(status().isOk());

        // 5. Fetch CSRF token & rotate refresh token
        MvcResult csrfResult =
                mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        MvcResult refreshResult =
                mockMvc.perform(
                                post("/api/v1/auth/refresh")
                                        .cookie(refreshCookie, xsrfCookie)
                                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                        .andExpect(status().isOk())
                        .andReturn();
        Cookie rotatedCookie = refreshResult.getResponse().getCookie("algolevel_refresh");
        assertThat(rotatedCookie).isNotNull();

        // 6. Forgot password -> reset password -> old refresh cookie revoked
        mockMvc.perform(
                        post("/api/v1/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());

        assertThat(sentEmails).hasSize(2);
        String resetToken = extractTokenFromEmail(sentEmails.get(1).getText(), "token=");

        mockMvc.perform(
                        post("/api/v1/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"token":"%s","newPassword":"NewStrongPass2!"}
                                        """
                                                .formatted(resetToken)))
                .andExpect(status().isOk());

        // Rotated cookie must now be rejected (401)
        mockMvc.perform(
                        post("/api/v1/auth/refresh")
                                .cookie(rotatedCookie, xsrfCookie)
                                .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());
    }

    private static String extractTokenFromEmail(String body, String key) {
        int idx = body.indexOf(key);
        assertThat(idx).isGreaterThanOrEqualTo(0);
        String tail = body.substring(idx + key.length());
        int end = tail.indexOf('\n');
        return (end >= 0 ? tail.substring(0, end) : tail).trim();
    }
}
