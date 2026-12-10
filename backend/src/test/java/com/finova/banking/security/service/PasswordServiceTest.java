package com.finova.banking.security.service;

import com.finova.banking.common.exception.BusinessRuleException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.*;

class PasswordServiceTest {

    private PasswordService passwordService;

    private static final String PASSWORD = "TestPassword123!";

    @BeforeEach
    void setUp() {

        passwordService = new PasswordService(
                new BCryptPasswordEncoder(4));
    }

    @Test
    void shouldHashPassword() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThat(hash)
                .isNotEqualTo(PASSWORD)
                .startsWith("$2a$");
    }

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {

        String first = passwordService.hashPassword(PASSWORD);
        String second = passwordService.hashPassword(PASSWORD);

        assertThat(first).isNotEqualTo(second);

        assertThat(passwordService.matches(PASSWORD, first))
                .isTrue();

        assertThat(passwordService.matches(PASSWORD, second))
                .isTrue();
    }

    @Test
    void shouldMatchCorrectPassword() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThat(passwordService.matches(PASSWORD, hash))
                .isTrue();
    }

    @Test
    void shouldRejectIncorrectPassword() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThat(passwordService.matches(
                "WrongPassword123!",
                hash)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "short" })
    void shouldRejectInvalidPassword(String password) {

        assertThatThrownBy(() -> passwordService.hashPassword(password)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void shouldAcceptMaximumLengthPassword() {

        String password = "a".repeat(72);

        String hash = passwordService.hashPassword(password);

        assertThat(passwordService.matches(password, hash))
                .isTrue();
    }

    @Test
    void shouldRejectPasswordExceeding72Bytes() {

        assertThatThrownBy(() -> passwordService.hashPassword("a".repeat(73)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("72 UTF-8 bytes");
    }

    @Test
    void shouldRejectMultibytePasswordExceedingLimit() {

        String password = "é".repeat(37);

        assertThatThrownBy(() -> passwordService.hashPassword(password))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("72 UTF-8 bytes");
    }

    @Test
    void shouldAcceptMultibytePasswordWithinLimit() {

        String password = "é".repeat(36);

        String hash = passwordService.hashPassword(password);

        assertThat(passwordService.matches(password, hash))
                .isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectMissingRawPassword(String password) {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThat(passwordService.matches(password, hash))
                .isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectMissingPasswordHash(String hash) {

        assertThat(passwordService.matches(PASSWORD, hash))
                .isFalse();
    }

    @Test
    void shouldRejectOversizedPasswordDuringVerification() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThat(passwordService.matches(
                "a".repeat(73),
                hash)).isFalse();
    }

    @Test
    void shouldRejectCurrentPasswordAsNewPassword() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThatThrownBy(() -> passwordService.validateNewPassword(
                PASSWORD,
                hash))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("must differ");
    }

    @Test
    void shouldAcceptDifferentNewPassword() {

        String hash = passwordService.hashPassword(PASSWORD);

        assertThatCode(() -> passwordService.validateNewPassword(
                "NewPassword456!",
                hash)).doesNotThrowAnyException();
    }
}