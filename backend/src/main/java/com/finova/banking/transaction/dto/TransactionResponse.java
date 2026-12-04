package com.finova.banking.transaction.dto;

import com.finova.banking.transaction.entity.TransactionStatus;
import com.finova.banking.transaction.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TransactionResponse(

        UUID id,

        String referenceNumber,

        TransactionType transactionType,

        UUID sourceAccountId,

        UUID destinationAccountId,

        BigDecimal amount,

        String currency,

        TransactionStatus status,

        String description,

        List<TransactionEntryResponse> entries,

        Instant createdAt

) {
}