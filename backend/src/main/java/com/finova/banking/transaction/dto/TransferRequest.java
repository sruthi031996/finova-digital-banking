package com.finova.banking.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferRequest(

        @NotNull(message = "Source account ID is required") UUID sourceAccountId,

        @NotNull(message = "Destination account ID is required") UUID destinationAccountId,

        @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be at least 0.01") @Digits(integer = 17, fraction = 2, message = "Amount must have at most 17 integer digits and 2 decimal places") BigDecimal amount,

        @Size(max = 255, message = "Description must not exceed 255 characters") String description

) {
}