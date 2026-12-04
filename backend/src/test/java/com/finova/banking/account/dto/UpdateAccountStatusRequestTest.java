package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountStatus;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class UpdateAccountStatusRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {

        validatorFactory = Validation.buildDefaultValidatorFactory();

        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {

        validatorFactory.close();
    }

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    @DisplayName("Should accept valid account statuses")
    void shouldAcceptValidAccountStatuses(
            AccountStatus status) {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                status,
                0L);

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = { 0, 1, 100, Long.MAX_VALUE })
    @DisplayName("Should accept nonnegative versions")
    void shouldAcceptValidVersions(long version) {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.ACTIVE,
                version);

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = { -1, -100, Long.MIN_VALUE })
    @DisplayName("Should reject negative versions")
    void shouldRejectNegativeVersions(long version) {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.ACTIVE,
                version);

        assertThat(validator.validate(request))
                .hasSize(1)
                .anySatisfy(violation -> {

                    assertThat(
                            violation.getPropertyPath().toString()).isEqualTo("version");

                    assertThat(violation.getMessage())
                            .isEqualTo(
                                    "Version must not be negative");
                });
    }

    @Test
    @DisplayName("Should reject missing account status")
    void shouldRejectMissingAccountStatus() {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                null,
                0L);

        assertThat(validator.validate(request))
                .hasSize(1)
                .anySatisfy(violation -> {

                    assertThat(
                            violation.getPropertyPath().toString()).isEqualTo("status");

                    assertThat(violation.getMessage())
                            .isEqualTo("Account status is required");
                });
    }

    @Test
    @DisplayName("Should reject missing version")
    void shouldRejectMissingVersion() {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                AccountStatus.FROZEN,
                null);

        assertThat(validator.validate(request))
                .hasSize(1)
                .anySatisfy(violation -> {

                    assertThat(
                            violation.getPropertyPath().toString()).isEqualTo("version");

                    assertThat(violation.getMessage())
                            .isEqualTo("Version is required");
                });
    }

    @Test
    @DisplayName("Should reject request with all fields missing")
    void shouldRejectAllMissingFields() {

        UpdateAccountStatusRequest request = new UpdateAccountStatusRequest(
                null,
                null);

        assertThat(validator.validate(request))
                .hasSize(2)
                .extracting(
                        violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder(
                        "status",
                        "version");
    }
}