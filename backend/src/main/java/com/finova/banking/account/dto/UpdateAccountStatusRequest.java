package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateAccountStatusRequest(

        @NotNull(message = "Account status is required") AccountStatus status,

        @NotNull(message = "Version is required") @PositiveOrZero(message = "Version must not be negative") Long version

) {
}