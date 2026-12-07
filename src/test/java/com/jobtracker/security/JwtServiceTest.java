package com.jobtracker.security;

import com.jobtracker.TestSecrets;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private final JwtProperties properties = new JwtProperties(TestSecrets.JWT_SECRET, Duration.ofHours(1));
    private final JwtService jwtService = new JwtService(properties);

    @Test
    void generatedToken_canBeParsedBack() {
        JwtService.IssuedToken issued = jwtService.generateToken(42L, "alice@example.com");

        assertThat(jwtService.parse(issued.token()))
                .contains(new AuthUser(42L, "alice@example.com"));
        assertThat(issued.expiresAt()).isAfter(Instant.now());
    }

    @Test
    void tamperedToken_isRejected() {
        String token = jwtService.generateToken(42L, "alice@example.com").token();
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(jwtService.parse(tampered)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKey_isRejected() {
        var otherKey = new JwtProperties("c2VjcmV0LWtleS10aGF0LWlzLWRpZmZlcmVudC0zMi1ieXRlcyE=", Duration.ofHours(1));
        String foreignToken = new JwtService(otherKey).generateToken(42L, "alice@example.com").token();

        assertThat(jwtService.parse(foreignToken)).isEmpty();
    }

    @Test
    void expiredToken_isRejected() {
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        String oldToken = new JwtService(properties, twoHoursAgo).generateToken(42L, "alice@example.com").token();

        assertThat(jwtService.parse(oldToken)).isEmpty();
    }

    @Test
    void garbage_isRejected() {
        assertThat(jwtService.parse("not-a-jwt")).isEmpty();
    }

    @Test
    void missingSecret_failsFast() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("", Duration.ofHours(1))))
                .isInstanceOf(IllegalStateException.class);
    }
}
