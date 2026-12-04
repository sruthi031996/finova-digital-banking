package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(

        UUID id,

        UUID customerId,

        String accountNumber,

        AccountType accountType,

        BigDecimal balance,

        String currency,

        AccountStatus status,

        Instant createdAt,

        Instant updatedAt,

        Long version

) {
}