
package com.finova.banking.customer.dto;

import com.finova.banking.customer.entity.CustomerStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateCustomerStatusRequest(

        @NotNull(message = "Customer status is required") CustomerStatus status,

        @NotNull(message = "Version is required") @PositiveOrZero(message = "Version must not be negative") Long version

) {
}
