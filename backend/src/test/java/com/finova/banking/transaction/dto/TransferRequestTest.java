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

class TransferRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private static final UUID SOURCE_ACCOUNT_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");

    private static final UUID DESTINATION_ACCOUNT_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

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
    void shouldAcceptValidTransferAmounts(String amount) {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal(amount),
                "Test transfer");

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
    void shouldRejectInvalidTransferAmounts(String amount) {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal(amount),
                "Test transfer");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("amount"));
    }

    @Test
    void shouldRejectNullSourceAccountId() {

        TransferRequest request = new TransferRequest(
                null,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("100.00"),
                "Test transfer");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("sourceAccountId"));
    }

    @Test
    void shouldRejectNullDestinationAccountId() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                null,
                new BigDecimal("100.00"),
                "Test transfer");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("destinationAccountId"));
    }

    @Test
    void shouldRejectNullAmount() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                null,
                "Test transfer");

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("amount"));
    }

    @Test
    void shouldAcceptNullDescription() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("100.00"),
                null);

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldAcceptEmptyDescription() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("100.00"),
                "");

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldAcceptMaximumLengthDescription() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("100.00"),
                "a".repeat(255));

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    void shouldRejectDescriptionExceedingMaximumLength() {

        TransferRequest request = new TransferRequest(
                SOURCE_ACCOUNT_ID,
                DESTINATION_ACCOUNT_ID,
                new BigDecimal("100.00"),
                "a".repeat(256));

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString()
                        .equals("description"));
    }
}