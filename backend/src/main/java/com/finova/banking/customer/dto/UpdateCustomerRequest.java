
package com.finova.banking.customer.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record UpdateCustomerRequest(

        @NotBlank(message = "First name is required") @Size(max = 100, message = "First name must not exceed 100 characters") String firstName,

        @NotBlank(message = "Last name is required") @Size(max = 100, message = "Last name must not exceed 100 characters") String lastName,

        @NotBlank(message = "Email is required") @Email(message = "Email must be valid") @Size(max = 255, message = "Email must not exceed 255 characters") String email,

        @NotBlank(message = "Phone number is required") @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "Phone number must be in international format") String phoneNumber,

        @NotNull(message = "Date of birth is required") @Past(message = "Date of birth must be in the past") LocalDate dateOfBirth,

        @NotNull(message = "Version is required") @PositiveOrZero(message = "Version must not be negative") Long version

) {
}
