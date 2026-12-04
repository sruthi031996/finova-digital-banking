package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountType;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CreateAccountRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private static final UUID CUSTOMER_ID = UUID.fromString(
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
    @EnumSource(AccountType.class)
    @DisplayName("Should accept valid account types")
    void shouldAcceptValidAccountTypes(AccountType accountType) {

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                accountType);

        assertThat(validator.validate(request))
                .isEmpty();
    }

    @Test
    @DisplayName("Should reject missing customer ID")
    void shouldRejectMissingCustomerId() {

        CreateAccountRequest request = new CreateAccountRequest(
                null,
                AccountType.CHECKING);

        assertThat(validator.validate(request))
                .hasSize(1)
                .anySatisfy(violation -> {

                    assertThat(
                            violation.getPropertyPath().toString()).isEqualTo("customerId");

                    assertThat(violation.getMessage())
                            .isEqualTo("Customer ID is required");
                });
    }

    @Test
    @DisplayName("Should reject missing account type")
    void shouldRejectMissingAccountType() {

        CreateAccountRequest request = new CreateAccountRequest(
                CUSTOMER_ID,
                null);

        assertThat(validator.validate(request))
                .hasSize(1)
                .anySatisfy(violation -> {

                    assertThat(
                            violation.getPropertyPath().toString()).isEqualTo("accountType");

                    assertThat(violation.getMessage())
                            .isEqualTo("Account type is required");
                });
    }

    @Test
    @DisplayName("Should reject request with all fields missing")
    void shouldRejectAllMissingFields() {

        CreateAccountRequest request = new CreateAccountRequest(null, null);

        assertThat(validator.validate(request))
                .hasSize(2)
                .extracting(
                        violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder(
                        "customerId",
                        "accountType");
    }
}