
package com.finova.banking.customer.dto;

import com.finova.banking.customer.entity.CustomerStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CustomerResponse(

        UUID id,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        LocalDate dateOfBirth,
        CustomerStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long version

) {
}
