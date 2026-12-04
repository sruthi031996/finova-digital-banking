package com.finova.banking.transaction.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WithdrawalRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private static final UUID ACCOUNT_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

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
    @ValueSource(strings = {
            "0.01",
            "1",
            "100.00",
            "250.50",
            "99999999999999999.99"
    })
    void shouldAcceptValidWithdrawalAmounts(String amount) {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal(amount),
                "Test withdrawal");

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0",
            "0.00",
            "-1.00",
            "-100.00",
            "0.001",
            "100.999",
            "100000000000000000.00"
    })
    void shouldRejectInvalidWithdrawalAmounts(String amount) {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal(amount),
                "Test withdrawal");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("amount"));
    }

    @Test
    void shouldRejectNullAccountId() {

        WithdrawalRequest request = new WithdrawalRequest(
                null,
                new BigDecimal("100.00"),
                "Test withdrawal");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("accountId"));
    }

    @Test
    void shouldRejectNullAmount() {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                null,
                "Test withdrawal");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("amount"));
    }

    @Test
    void shouldAcceptNullDescription() {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal("100.00"),
                null);

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldAcceptEmptyDescription() {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal("100.00"),
                "");

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldAcceptMaximumLengthDescription() {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal("100.00"),
                "a".repeat(255));

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldRejectDescriptionExceedingMaximumLength() {

        WithdrawalRequest request = new WithdrawalRequest(
                ACCOUNT_ID,
                new BigDecimal("100.00"),
                "a".repeat(256));

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("description"));
    }
}