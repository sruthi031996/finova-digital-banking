package com.finova.banking.transaction.dto;

import com.finova.banking.transaction.entity.EntryType;
import com.finova.banking.transaction.entity.TransactionStatus;
import com.finova.banking.transaction.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionHistoryResponse(

        UUID entryId,

        UUID transactionId,

        String referenceNumber,

        UUID accountId,

        TransactionType transactionType,

        EntryType entryType,

        BigDecimal amount,

        String currency,

        BigDecimal balanceBefore,

        BigDecimal balanceAfter,

        TransactionStatus status,

        String description,

        Instant createdAt

) {
}