
package com.finova.banking.customer.dto;

import com.finova.banking.customer.entity.CustomerStatus;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class UpdateCustomerStatusRequestTest {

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
    @EnumSource(CustomerStatus.class)
    @DisplayName("Should accept valid customer statuses")
    void shouldAcceptValidStatus(CustomerStatus status) {

        var request = new UpdateCustomerStatusRequest(status, 0L);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    @DisplayName("Should reject missing status")
    void shouldRejectMissingStatus() {

        var request = new UpdateCustomerStatusRequest(null, 0L);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals("status"));
    }

    @Test
    @DisplayName("Should reject negative version")
    void shouldRejectNegativeVersion() {

        var request = new UpdateCustomerStatusRequest(
                CustomerStatus.ACTIVE, -1L);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals("version"));
    }

    @Test
    @DisplayName("Should reject missing version")
    void shouldRejectMissingVersion() {

        var request = new UpdateCustomerStatusRequest(
                CustomerStatus.ACTIVE, null);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals("version"));
    }
}
