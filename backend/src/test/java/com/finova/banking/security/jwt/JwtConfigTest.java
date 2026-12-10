package com.finova.banking.security.jwt;

import com.finova.banking.security.config.JwtConfig;
import com.finova.banking.security.config.JwtProperties;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.*;

class JwtConfigTest {

    private final JwtConfig config = new JwtConfig();

    private JwtProperties properties(String secret) {

        return new JwtProperties(
                secret,
                "finova-digital-banking",
                "finova-api",
                900);
    }

    @Test
    void shouldCreateValidSigningKey() {

        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        String secret = Base64.getEncoder()
                .encodeToString(bytes);

        var key = config.jwtSecretKey(properties(secret));

        assertThat(key.getAlgorithm())
                .isEqualTo("HmacSHA256");

        assertThat(key.getEncoded()).hasSize(32);
    }

    @Test
    void shouldRejectInvalidBase64Secret() {

        assertThatThrownBy(() -> config.jwtSecretKey(
                properties("invalid!!!"))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectShortSigningKey() {

        String secret = Base64.getEncoder()
                .encodeToString(new byte[16]);

        assertThatThrownBy(() -> config.jwtSecretKey(properties(secret))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectMissingSecret() {

        assertThatThrownBy(() -> config.jwtSecretKey(properties(null))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectEmptySecret() {

        assertThatThrownBy(() -> config.jwtSecretKey(properties(""))).isInstanceOf(IllegalStateException.class);
    }
}