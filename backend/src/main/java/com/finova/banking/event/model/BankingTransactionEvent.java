package com.finova.banking.event.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BankingTransactionEvent(
        UUID eventId,
        int schemaVersion,
        String eventType,
        UUID transactionId,
        String referenceNumber,
        UUID sourceAccountId,
        UUID destinationAccountId,
        BigDecimal amount,
        String currency,
        UUID initiatedByUserId,
        Instant occurredAt) {
}