package com.algolevel.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.common.exception.DomainException;
import com.algolevel.user.dto.UserAuthSnapshot;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static AuthProperties propsWithTtlMinutes(long minutes) {
        AuthProperties props = new AuthProperties();
        props.getJwt().setSecret("0123456789abcdef0123456789abcdef0123456789abcdef");
        props.getJwt().setIssuer("algolevel-api");
        props.getJwt().setAccessTokenTtlMinutes(minutes);
        return props;
    }

    private static UserAuthSnapshot sampleUser() {
        return new UserAuthSnapshot(
                UUID.randomUUID(),
                "alice@example.com",
                "alice_dev",
                "hash",
                true,
                true,
                0,
                null,
                Set.of("STUDENT"),
                Instant.now());
    }

    @Test
    void issueAndParseValidAccessToken() {
        JwtService jwtService = new JwtService(propsWithTtlMinutes(15));
        UserAuthSnapshot user = sampleUser();

        String token = jwtService.issueAccessToken(user);
        JwtService.AccessTokenClaims claims = jwtService.parseAccessToken(token);

        assertThat(claims.userId()).isEqualTo(user.id());
        assertThat(claims.email()).isEqualTo("alice@example.com");
        assertThat(claims.username()).isEqualTo("alice_dev");
        assertThat(claims.roles()).containsExactly("STUDENT");
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwtService = new JwtService(propsWithTtlMinutes(15));
        String token = jwtService.issueAccessToken(sampleUser());
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        assertThatThrownBy(() -> jwtService.parseAccessToken(tampered))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Invalid or expired");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwtService = new JwtService(propsWithTtlMinutes(-1));
        String token = jwtService.issueAccessToken(sampleUser());

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("Invalid or expired");
    }
}
