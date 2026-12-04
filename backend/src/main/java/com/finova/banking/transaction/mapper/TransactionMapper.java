package com.finova.banking.transaction.mapper;

import com.finova.banking.account.entity.Account;

import com.finova.banking.transaction.dto.*;
import com.finova.banking.transaction.entity.*;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class TransactionMapper {

    public Transaction toDepositEntity(
            DepositRequest request,
            Account account,
            String referenceNumber,
            UUID idempotencyKey,
            String requestHash) {

        Transaction transaction = createBaseTransaction(
                TransactionType.DEPOSIT,
                request.amount(),
                request.description(),
                referenceNumber,
                idempotencyKey,
                requestHash);

        transaction.setDestinationAccount(account);

        return transaction;
    }

    public Transaction toWithdrawalEntity(
            WithdrawalRequest request,
            Account account,
            String referenceNumber,
            UUID idempotencyKey,
            String requestHash) {

        Transaction transaction = createBaseTransaction(
                TransactionType.WITHDRAWAL,
                request.amount(),
                request.description(),
                referenceNumber,
                idempotencyKey,
                requestHash);

        transaction.setSourceAccount(account);

        return transaction;
    }

    public Transaction toTransferEntity(
            TransferRequest request,
            Account sourceAccount,
            Account destinationAccount,
            String referenceNumber,
            UUID idempotencyKey,
            String requestHash) {

        Transaction transaction = createBaseTransaction(
                TransactionType.TRANSFER,
                request.amount(),
                request.description(),
                referenceNumber,
                idempotencyKey,
                requestHash);

        transaction.setSourceAccount(sourceAccount);
        transaction.setDestinationAccount(destinationAccount);

        return transaction;
    }

    public TransactionEntry toEntryEntity(
            Transaction transaction,
            Account account,
            EntryType entryType,
            BigDecimal balanceBefore,
            BigDecimal balanceAfter) {

        TransactionEntry entry = new TransactionEntry();

        entry.setTransaction(transaction);
        entry.setAccount(account);
        entry.setEntryType(entryType);
        entry.setAmount(transaction.getAmount());
        entry.setBalanceBefore(balanceBefore);
        entry.setBalanceAfter(balanceAfter);
        entry.setCreatedAt(transaction.getCreatedAt());

        return entry;
    }

    public TransactionResponse toResponse(
            Transaction transaction,
            List<TransactionEntry> entries) {

        return new TransactionResponse(

                transaction.getId(),

                transaction.getReferenceNumber(),

                transaction.getTransactionType(),

                transaction.getSourceAccount() == null
                        ? null
                        : transaction.getSourceAccount().getId(),

                transaction.getDestinationAccount() == null
                        ? null
                        : transaction.getDestinationAccount().getId(),

                transaction.getAmount(),

                transaction.getCurrency(),

                transaction.getStatus(),

                transaction.getDescription(),

                entries.stream()
                        .map(this::toEntryResponse)
                        .toList(),

                transaction.getCreatedAt());
    }

    public TransactionEntryResponse toEntryResponse(
            TransactionEntry entry) {

        return new TransactionEntryResponse(

                entry.getId(),

                entry.getAccount().getId(),

                entry.getAccount().getAccountNumber(),

                entry.getEntryType(),

                entry.getAmount(),

                entry.getBalanceBefore(),

                entry.getBalanceAfter(),

                entry.getCreatedAt());
    }

    public TransactionHistoryResponse toHistoryResponse(
            TransactionEntry entry) {

        Transaction transaction = entry.getTransaction();

        return new TransactionHistoryResponse(

                entry.getId(),

                transaction.getId(),

                transaction.getReferenceNumber(),

                entry.getAccount().getId(),

                transaction.getTransactionType(),

                entry.getEntryType(),

                entry.getAmount(),

                transaction.getCurrency(),

                entry.getBalanceBefore(),

                entry.getBalanceAfter(),

                transaction.getStatus(),

                transaction.getDescription(),

                entry.getCreatedAt());
    }

    private Transaction createBaseTransaction(
            TransactionType transactionType,
            BigDecimal amount,
            String description,
            String referenceNumber,
            UUID idempotencyKey,
            String requestHash) {

        Transaction transaction = new Transaction();

        transaction.setTransactionType(transactionType);

        transaction.setAmount(
                amount.setScale(2, RoundingMode.UNNECESSARY));

        transaction.setCurrency("USD");
        transaction.setStatus(TransactionStatus.COMPLETED);
        transaction.setDescription(description);
        transaction.setReferenceNumber(referenceNumber);
        transaction.setIdempotencyKey(idempotencyKey);
        transaction.setRequestHash(requestHash);
        transaction.setCreatedAt(Instant.now());

        return transaction;
    }
}