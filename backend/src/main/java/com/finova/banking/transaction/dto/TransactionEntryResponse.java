package com.finova.banking.transaction.dto;

import com.finova.banking.transaction.entity.EntryType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionEntryResponse(

        UUID id,

        UUID accountId,

        String accountNumber,

        EntryType entryType,

        BigDecimal amount,

        BigDecimal balanceBefore,

        BigDecimal balanceAfter,

        Instant createdAt

) {
}