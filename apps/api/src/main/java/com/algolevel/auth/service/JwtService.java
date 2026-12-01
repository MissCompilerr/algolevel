package com.algolevel.auth.service;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.security.AccessTokenAuthenticator;
import com.algolevel.user.dto.UserAuthSnapshot;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class JwtService implements AccessTokenAuthenticator {

    private final AuthProperties authProperties;
    private final Key signingKey;

    public JwtService(AuthProperties authProperties) {
        this.authProperties = authProperties;
        String secret = authProperties.getJwt().getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "app.auth.jwt.secret must be at least 32 bytes for HS256 signing");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccessToken(UserAuthSnapshot user) {
        Instant now = Instant.now();
        Instant expiresAt =
                now.plus(authProperties.getJwt().getAccessTokenTtlMinutes(), ChronoUnit.MINUTES);

        return Jwts.builder()
                .setSubject(user.id().toString())
                .setIssuer(authProperties.getJwt().getIssuer())
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiresAt))
                .claim("email", user.email())
                .claim("username", user.username())
                .claim("roles", user.roles())
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public long getAccessTokenTtlSeconds() {
        return authProperties.getJwt().getAccessTokenTtlMinutes() * 60L;
    }

    public AccessTokenClaims parseAccessToken(String token) {
        try {
            Claims claims =
                    Jwts.parserBuilder()
                            .setSigningKey(signingKey)
                            .requireIssuer(authProperties.getJwt().getIssuer())
                            .build()
                            .parseClaimsJws(token)
                            .getBody();

            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String username = claims.get("username", String.class);
            Object rawRoles = claims.get("roles");
            Set<String> roles =
                    rawRoles instanceof Collection<?> col
                            ? col.stream()
                                    .map(Object::toString)
                                    .collect(Collectors.toUnmodifiableSet())
                            : Set.of();
            return new AccessTokenClaims(userId, email, username, roles);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new DomainException(
                    "Invalid or expired access token", HttpStatus.UNAUTHORIZED, "INVALID_TOKEN");
        }
    }

    @Override
    public Optional<AuthenticatedUser> authenticateBearer(String token) {
        try {
            AccessTokenClaims claims = parseAccessToken(token);
            return Optional.of(new AuthenticatedUser(claims.userId(), claims.roles()));
        } catch (DomainException ex) {
            return Optional.empty();
        }
    }

    public record AccessTokenClaims(
            UUID userId, String email, String username, Set<String> roles) {}
}
