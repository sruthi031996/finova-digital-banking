
package com.finova.banking.customer.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UpdateCustomerRequestTest {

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

    private UpdateCustomerRequest createRequest(Long version) {

        return new UpdateCustomerRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15),
                version);
    }

    @ParameterizedTest
    @ValueSource(longs = { 0L, 1L, 100L })
    @DisplayName("Should accept valid customer versions")
    void shouldAcceptValidVersion(long version) {

        assertThat(
                validator.validate(createRequest(version))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(longs = { -1L, -100L })
    @DisplayName("Should reject negative versions")
    void shouldRejectNegativeVersion(long version) {

        assertThat(validator.validate(createRequest(version)))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals("version"));
    }

    @Test
    @DisplayName("Should reject missing version")
    void shouldRejectMissingVersion() {

        assertThat(validator.validate(createRequest(null)))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals("version"));
    }
}
