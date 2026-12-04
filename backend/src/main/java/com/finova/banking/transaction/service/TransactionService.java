package com.finova.banking.transaction.service;

import com.finova.banking.transaction.dto.DepositRequest;
import com.finova.banking.transaction.dto.WithdrawalRequest;
import com.finova.banking.transaction.dto.TransferRequest;
import com.finova.banking.transaction.dto.TransactionResponse;
import com.finova.banking.transaction.dto.TransactionHistoryResponse;
import com.finova.banking.transaction.entity.TransactionType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.UUID;

public interface TransactionService {

    TransactionResponse deposit(
            DepositRequest request,
            UUID idempotencyKey);

    TransactionResponse withdraw(
            WithdrawalRequest request,
            UUID idempotencyKey);

    TransactionResponse transfer(
            TransferRequest request,
            UUID idempotencyKey);

    TransactionResponse getTransactionById(UUID id);

    TransactionResponse getTransactionByReference(
            String referenceNumber);

    Page<TransactionHistoryResponse> getAccountHistory(
            UUID accountId,
            Instant startDate,
            Instant endDate,
            TransactionType transactionType,
            Pageable pageable);
}