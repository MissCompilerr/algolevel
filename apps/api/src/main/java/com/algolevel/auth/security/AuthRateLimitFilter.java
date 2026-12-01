package com.algolevel.auth.security;

import com.algolevel.auth.service.RateLimitService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Map<String, EndpointLimit> LIMITED_ENDPOINTS =
            Map.of(
                    "/api/v1/auth/login", new EndpointLimit("login", 20),
                    "/api/v1/auth/register", new EndpointLimit("register", 10),
                    "/api/v1/auth/forgot-password", new EndpointLimit("forgot", 10),
                    "/api/v1/auth/resend-verification", new EndpointLimit("resend", 10));

    private final ObjectProvider<RateLimitService> rateLimitServiceProvider;
    private final ObjectMapper objectMapper;

    public AuthRateLimitFilter(
            ObjectProvider<RateLimitService> rateLimitServiceProvider, ObjectMapper objectMapper) {
        this.rateLimitServiceProvider = rateLimitServiceProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        RateLimitService rateLimitService = rateLimitServiceProvider.getIfAvailable();
        if (rateLimitService != null && HttpMethod.POST.matches(request.getMethod())) {
            EndpointLimit limit = LIMITED_ENDPOINTS.get(request.getRequestURI());
            if (limit != null
                    && !rateLimitService.tryConsumeIp(
                            limit.action(), request.getRemoteAddr(), limit.maxPerMinute())) {
                writeRateLimitProblem(request, response);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private void writeRateLimitProblem(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Too many authentication requests; please retry after 60 seconds");
        problem.setTitle("Rate Limit Exceeded");
        problem.setType(URI.create("https://algolevel.dev/errors/rate_limit_exceeded"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("timestamp", Instant.now().toString());
        problem.setProperty("errorCode", "RATE_LIMIT_EXCEEDED");
        String requestId = MDC.get("X-Request-Id");
        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", "60");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private record EndpointLimit(String action, int maxPerMinute) {}
}
