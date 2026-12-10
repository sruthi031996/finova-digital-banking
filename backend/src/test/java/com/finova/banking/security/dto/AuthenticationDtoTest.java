package com.finova.banking.security.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationDtoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private RegisterRequest registration(
            String email,
            String password) {
        return new RegisterRequest(
                "Emma",
                "Wilson",
                email,
                "+14695550123",
                LocalDate.of(1990, 5, 15),
                password);
    }

    @Test
    void shouldAcceptValidRegistration() {

        var request = registration(
                "emma@example.com",
                "TestPassword123!");

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "invalid-email", " " })
    void shouldRejectInvalidRegistrationEmail(String email) {

        var request = registration(
                email,
                "TestPassword123!");

        assertThat(validator.validate(request))
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("email"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "short", " " })
    void shouldRejectInvalidRegistrationPassword(
            String password) {

        var request = registration(
                "emma@example.com",
                password);

        assertThat(validator.validate(request))
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("password"));
    }

    @Test
    void shouldRejectPasswordExceedingMaximumLength() {

        var request = registration(
                "emma@example.com",
                "a".repeat(73));

        assertThat(validator.validate(request))
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("password"));
    }

    @Test
    void shouldRejectFutureDateOfBirth() {

        var request = new RegisterRequest(
                "Emma",
                "Wilson",
                "emma@example.com",
                "+14695550123",
                LocalDate.now().plusDays(1),
                "TestPassword123!");

        assertThat(validator.validate(request))
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("dateOfBirth"));
    }

    @Test
    void shouldRejectInvalidPhoneNumber() {

        var request = new RegisterRequest(
                "Emma",
                "Wilson",
                "emma@example.com",
                "12345",
                LocalDate.of(1990, 5, 15),
                "TestPassword123!");

        assertThat(validator.validate(request))
                .anyMatch(v -> v.getPropertyPath()
                        .toString().equals("phoneNumber"));
    }

    @Test
    void shouldAcceptValidLogin() {

        var request = new LoginRequest(
                "emma@example.com",
                "TestPassword123!");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void shouldRejectInvalidLoginEmail() {

        var request = new LoginRequest(
                "invalid-email",
                "TestPassword123!");

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectMissingLoginPassword(String password) {

        var request = new LoginRequest(
                "emma@example.com",
                password);

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @Test
    void shouldAcceptValidRefreshToken() {

        var request = new RefreshTokenRequest("test-token");

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectMissingRefreshToken(String token) {

        var request = new RefreshTokenRequest(token);

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @Test
    void shouldRejectOversizedRefreshToken() {

        var request = new RefreshTokenRequest(
                "a".repeat(513));

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @Test
    void shouldAcceptValidLogoutRequest() {

        var request = new LogoutRequest("test-token");

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " " })
    void shouldRejectMissingLogoutToken(String token) {

        var request = new LogoutRequest(token);

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @Test
    void shouldAcceptValidPasswordChange() {

        var request = new ChangePasswordRequest(
                "OldPassword123!",
                "NewPassword456!");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void shouldRejectMissingCurrentPassword() {

        var request = new ChangePasswordRequest(
                "",
                "NewPassword456!");

        assertThat(validator.validate(request)).isNotEmpty();
    }

    @Test
    void shouldRejectShortNewPassword() {

        var request = new ChangePasswordRequest(
                "OldPassword123!",
                "short");

        assertThat(validator.validate(request)).isNotEmpty();
    }
}