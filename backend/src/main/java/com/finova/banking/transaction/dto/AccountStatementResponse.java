package com.finova.banking.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AccountStatementResponse(

        UUID accountId,

        String accountNumber,

        String currency,

        Instant startDate,

        Instant endDate,

        BigDecimal openingBalance,

        BigDecimal closingBalance,

        BigDecimal totalCredits,

        BigDecimal totalDebits,

        long transactionCount,

        List<TransactionHistoryResponse> entries,

        Instant generatedAt

) {
}