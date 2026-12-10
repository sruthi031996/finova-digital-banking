package com.finova.banking.security.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class RefreshTokenGeneratorTest {

    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();

    @Test
    void shouldGenerateUrlSafeToken() {

        String token = generator.generateToken();

        assertThat(token)
                .hasSize(43)
                .matches("[A-Za-z0-9_-]+");
    }

    @Test
    void shouldGenerateUniqueTokens() {

        Set<String> tokens = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            tokens.add(generator.generateToken());
        }

        assertThat(tokens).hasSize(1000);
    }

    @Test
    void shouldGenerateSha256Hash() {

        String hash = generator.hashToken(
                generator.generateToken());

        assertThat(hash)
                .hasSize(64)
                .matches("[a-f0-9]+");
    }

    @Test
    void shouldGenerateConsistentHash() {

        String token = generator.generateToken();

        assertThat(generator.hashToken(token))
                .isEqualTo(generator.hashToken(token));
    }

    @Test
    void shouldGenerateDifferentHashes() {

        assertThat(generator.hashToken("token-one"))
                .isNotEqualTo(
                        generator.hashToken("token-two"));
    }

    @Test
    void shouldRejectNullToken() {

        assertThatThrownBy(() -> generator.hashToken(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectBlankToken() {

        assertThatThrownBy(() -> generator.hashToken(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldMatchKnownSha256Value() {

        assertThat(generator.hashToken("abc"))
                .isEqualTo(
                        "ba7816bf8f01cfea414140de5dae2223"
                                + "b00361a396177a9cb410ff61f20015ad");
    }
}