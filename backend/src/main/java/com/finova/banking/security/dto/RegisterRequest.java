package com.finova.banking.security.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record RegisterRequest(

        @NotBlank(message = "First name is required") @Size(max = 100) String firstName,

        @NotBlank(message = "Last name is required") @Size(max = 100) String lastName,

        @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 255) String email,

        @NotBlank(message = "Phone number is required") @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "Invalid phone number") String phoneNumber,

        @NotNull(message = "Date of birth is required") @Past(message = "Date of birth must be in the past") LocalDate dateOfBirth,

        @NotBlank(message = "Password is required") @Size(min = 12, max = 72, message = "Password must contain 12 to 72 characters") String password

) {
}