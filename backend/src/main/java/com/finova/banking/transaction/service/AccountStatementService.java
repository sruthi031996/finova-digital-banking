package com.finova.banking.transaction.service;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.repository.AccountRepository;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.ResourceNotFoundException;

import com.finova.banking.transaction.dto.AccountStatementResponse;
import com.finova.banking.transaction.dto.TransactionHistoryResponse;

import com.finova.banking.transaction.entity.EntryType;
import com.finova.banking.transaction.entity.TransactionEntry;

import com.finova.banking.transaction.mapper.TransactionMapper;
import com.finova.banking.transaction.repository.TransactionEntryRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountStatementService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private static final long MAX_STATEMENT_DAYS = 366;

    private static final long MAX_STATEMENT_ENTRIES = 10000;

    private final AccountRepository accountRepository;

    private final TransactionEntryRepository entryRepository;

    private final TransactionMapper transactionMapper;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AccountStatementResponse generateStatement(
            UUID accountId,
            Instant startDate,
            Instant endDate) {

        validateDateRange(startDate, endDate);

        Account account = accountRepository
                .findById(accountId)
                .orElseThrow(
                        () -> new ResourceNotFoundException(
                                "Account not found"));

        long entryCount = entryRepository
                .countByAccount_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        accountId,
                        startDate,
                        endDate);

        if (entryCount > MAX_STATEMENT_ENTRIES) {

            throw new BusinessRuleException(
                    "Statement contains too many transactions. "
                            + "Select a shorter date range");
        }

        BigDecimal openingBalance = calculateOpeningBalance(
                accountId,
                startDate);

        List<TransactionEntry> entries = entryRepository.findStatementEntries(
                accountId,
                startDate,
                endDate);

        BigDecimal totalCredits = calculateTotal(
                entries,
                EntryType.CREDIT);

        BigDecimal totalDebits = calculateTotal(
                entries,
                EntryType.DEBIT);

        BigDecimal closingBalance = openingBalance
                .add(totalCredits)
                .subtract(totalDebits);

        List<TransactionHistoryResponse> history = entries.stream()
                .map(transactionMapper::toHistoryResponse)
                .toList();

        return new AccountStatementResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getCurrency(),
                startDate,
                endDate,
                openingBalance,
                closingBalance,
                totalCredits,
                totalDebits,
                entries.size(),
                history,
                Instant.now());
    }

    private BigDecimal calculateOpeningBalance(
            UUID accountId,
            Instant startDate) {

        BigDecimal historicalCredits = entryRepository.sumAmountBeforeDate(
                accountId,
                EntryType.CREDIT,
                startDate);

        BigDecimal historicalDebits = entryRepository.sumAmountBeforeDate(
                accountId,
                EntryType.DEBIT,
                startDate);

        return zeroIfNull(historicalCredits)
                .subtract(zeroIfNull(historicalDebits));
    }

    private BigDecimal calculateTotal(
            List<TransactionEntry> entries,
            EntryType entryType) {

        return entries.stream()
                .filter(entry -> entry.getEntryType() == entryType)
                .map(TransactionEntry::getAmount)
                .reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal zeroIfNull(BigDecimal amount) {

        return amount == null ? ZERO : amount;
    }

    private void validateDateRange(
            Instant startDate,
            Instant endDate) {

        if (startDate == null || endDate == null) {

            throw new BusinessRuleException(
                    "Start date and end date are required");
        }

        if (!startDate.isBefore(endDate)) {

            throw new BusinessRuleException(
                    "Start date must be before end date");
        }

        if (Duration.between(startDate, endDate)
                .compareTo(
                        Duration.ofDays(MAX_STATEMENT_DAYS)) > 0) {

            throw new BusinessRuleException(
                    "Statement date range must not exceed 366 days");
        }
    }
}