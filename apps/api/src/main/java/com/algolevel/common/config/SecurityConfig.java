package com.algolevel.common.config;

import com.algolevel.common.security.JwtAuthenticationFilter;
import com.algolevel.common.security.ProblemDetailSecurityHandlers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final CorsConfigurationSource corsConfigurationSource;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ProblemDetailSecurityHandlers securityHandlers;
    private final boolean cookieSecure;
    private final String cookieSameSite;

    public SecurityConfig(
            CorsConfigurationSource corsConfigurationSource,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ProblemDetailSecurityHandlers securityHandlers,
            @Value("${app.auth.cookie.secure:false}") boolean cookieSecure,
            @Value("${app.auth.cookie.same-site:Lax}") String cookieSameSite) {
        this.corsConfigurationSource = corsConfigurationSource;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.securityHandlers = securityHandlers;
        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        CsrfTokenRequestAttributeHandler csrfRequestHandler =
                new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        RequestMatcher csrfIgnored =
                new OrRequestMatcher(
                        new AntPathRequestMatcher("/api/v1/auth/register", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/login", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/verify-email", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/resend-verification", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/forgot-password", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/reset-password", "POST"),
                        new AntPathRequestMatcher("/api/v1/auth/oauth2/**"),
                        new AntPathRequestMatcher("/api/v1/guest/**"),
                        new AntPathRequestMatcher("/api/v1/analytics/events"),
                        new AntPathRequestMatcher("/api/v1/analytics/events/batch"),
                        new AntPathRequestMatcher("/api/v1/study/**"),
                        new AntPathRequestMatcher("/api/v1/progress/**"),
                        new AntPathRequestMatcher("/api/v1/quizzes/**"),
                        new AntPathRequestMatcher("/api/v1/practice/**"),
                        request -> {
                            String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
                            return auth != null && auth.startsWith("Bearer ");
                        });

        CookieCsrfTokenRepository csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookieCustomizer(
                cookie -> cookie.secure(cookieSecure).sameSite(cookieSameSite));

        http.csrf(
                        csrf ->
                                csrf.csrfTokenRepository(csrfRepo)
                                        .csrfTokenRequestHandler(csrfRequestHandler)
                                        .ignoringRequestMatchers(csrfIgnored))
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .headers(
                        headers ->
                                headers.contentTypeOptions(ct -> {})
                                        .referrerPolicy(
                                                ref ->
                                                        ref.policy(
                                                                org.springframework.security.web
                                                                        .header.writers
                                                                        .ReferrerPolicyHeaderWriter
                                                                        .ReferrerPolicy
                                                                        .STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                                        .permissionsPolicy(
                                                perm ->
                                                        perm.policy(
                                                                "camera=(), microphone=(),"
                                                                        + " geolocation=()")))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(
                        ex ->
                                ex.authenticationEntryPoint(securityHandlers)
                                        .accessDeniedHandler(securityHandlers))
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                HttpMethod.GET,
                                                "/api/v1/ping",
                                                "/api/v1/features",
                                                "/api/v1/worlds",
                                                "/api/v1/worlds/**",
                                                "/api/v1/algorithms/**",
                                                "/api/v1/progress/**",
                                                "/api/v1/practice/**",
                                                "/api/v1/study/**",
                                                "/api/v1/auth/csrf",
                                                "/api/v1/auth/oauth2/google/url",
                                                "/actuator/health/**",
                                                "/actuator/prometheus",
                                                "/v3/api-docs/**",
                                                "/swagger-ui/**")
                                        .permitAll()
                                        .requestMatchers(
                                                HttpMethod.POST,
                                                "/api/v1/auth/register",
                                                "/api/v1/auth/login",
                                                "/api/v1/auth/refresh",
                                                "/api/v1/auth/logout",
                                                "/api/v1/auth/verify-email",
                                                "/api/v1/auth/resend-verification",
                                                "/api/v1/auth/forgot-password",
                                                "/api/v1/auth/reset-password",
                                                "/api/v1/auth/oauth2/google",
                                                "/api/v1/guest/session",
                                                "/api/v1/analytics/events",
                                                "/api/v1/analytics/events/batch",
                                                "/api/v1/study/**",
                                                "/api/v1/practice/**",
                                                "/api/v1/progress/**",
                                                "/api/v1/quizzes/**")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .addFilterBefore(
                        jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
