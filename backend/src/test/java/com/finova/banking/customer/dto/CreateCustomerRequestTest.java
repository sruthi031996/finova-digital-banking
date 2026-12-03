
package com.finova.banking.customer.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CreateCustomerRequestTest {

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

    private CreateCustomerRequest createRequest(
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            LocalDate dateOfBirth) {
        return new CreateCustomerRequest(
                firstName,
                lastName,
                email,
                phoneNumber,
                dateOfBirth);
    }

    private void assertInvalidField(
            CreateCustomerRequest request,
            String field) {
        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath()
                        .toString().equals(field));
    }

    @Test
    @DisplayName("Should accept valid customer request")
    void shouldAcceptValidRequest() {

        var request = createRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        assertThat(validator.validate(request)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   " })
    @DisplayName("Should reject invalid first names")
    void shouldRejectInvalidFirstName(String firstName) {

        var request = createRequest(
                firstName,
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        assertInvalidField(request, "firstName");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "   " })
    @DisplayName("Should reject invalid last names")
    void shouldRejectInvalidLastName(String lastName) {

        var request = createRequest(
                "Alex",
                lastName,
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        assertInvalidField(request, "lastName");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "invalid-email",
            "alex@",
            "@example.com",
            "alex example.com"
    })
    @DisplayName("Should reject invalid emails")
    void shouldRejectInvalidEmail(String email) {

        var request = createRequest(
                "Alex",
                "Morgan",
                email,
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        assertInvalidField(request, "email");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "1234567890",
            "+0123456789",
            "+123",
            "+1234567890123456",
            "+1ABC123456"
    })
    @DisplayName("Should reject invalid phone numbers")
    void shouldRejectInvalidPhoneNumber(String phoneNumber) {

        var request = createRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                phoneNumber,
                LocalDate.of(1995, 5, 15));

        assertInvalidField(request, "phoneNumber");
    }

    @ParameterizedTest
    @ValueSource(ints = { 100, 101 })
    @DisplayName("Should validate first name length boundary")
    void shouldValidateFirstNameLength(int length) {

        var request = createRequest(
                "A".repeat(length),
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.of(1995, 5, 15));

        if (length == 100) {
            assertThat(validator.validate(request)).isEmpty();
        } else {
            assertInvalidField(request, "firstName");
        }
    }

    @Test
    @DisplayName("Should reject future date of birth")
    void shouldRejectFutureDateOfBirth() {

        var request = createRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.now().plusDays(1));

        assertInvalidField(request, "dateOfBirth");
    }

    @Test
    @DisplayName("Should reject current date of birth")
    void shouldRejectCurrentDateOfBirth() {

        var request = createRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                LocalDate.now());

        assertInvalidField(request, "dateOfBirth");
    }

    @Test
    @DisplayName("Should reject missing date of birth")
    void shouldRejectMissingDateOfBirth() {

        var request = createRequest(
                "Alex",
                "Morgan",
                "alex@example.com",
                "+15550101234",
                null);

        assertInvalidField(request, "dateOfBirth");
    }
}
