package com.finova.banking.account.dto;

import com.finova.banking.account.entity.AccountStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountBalanceResponse(

        UUID accountId,

        String accountNumber,

        BigDecimal balance,

        String currency,

        AccountStatus status,

        Instant updatedAt

) {
}