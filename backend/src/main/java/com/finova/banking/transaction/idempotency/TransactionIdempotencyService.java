package com.finova.banking.transaction.idempotency;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionIdempotencyService {

        private final TransactionRepository transactionRepository;
        private final IdempotencyLockManager idempotencyLockManager;

        @Transactional(propagation = Propagation.MANDATORY)
        public Optional<Transaction> findExistingTransaction(
                        UUID userId,
                        UUID idempotencyKey,
                        String requestHash) {

                if (userId == null) {
                        throw new BusinessRuleException(
                                        "User ID is required");
                }

                if (idempotencyKey == null) {
                        throw new BusinessRuleException(
                                        "Idempotency key is required");
                }

                if (requestHash == null
                                || !requestHash.matches("[a-f0-9]{64}")) {

                        throw new IllegalArgumentException(
                                        "Invalid transaction request hash");
                }

                idempotencyLockManager.acquireLock(
                                userId,
                                idempotencyKey);

                Optional<Transaction> existingTransaction = transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                userId,
                                                idempotencyKey);

                if (existingTransaction.isPresent()) {

                        Transaction transaction = existingTransaction.get();

                        if (!requestHash.equals(
                                        transaction.getRequestHash())) {

                                throw new DuplicateResourceException(
                                                "Idempotency key has already been used "
                                                                + "with a different request");
                        }
                }

                return existingTransaction;
        }
}