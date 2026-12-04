package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateAccountRequest(

        @NotNull(message = "Customer ID is required") UUID customerId,

        @NotNull(message = "Account type is required") AccountType accountType

) {
}