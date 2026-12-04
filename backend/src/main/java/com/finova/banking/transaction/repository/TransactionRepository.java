package com.finova.banking.transaction.repository;

import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, UUID> {

    Optional<Transaction> findByReferenceNumber(
            String referenceNumber);

    Optional<Transaction> findByIdempotencyKey(
            UUID idempotencyKey);

    boolean existsByReferenceNumber(
            String referenceNumber);

    boolean existsByIdempotencyKey(
            UUID idempotencyKey);

    Page<Transaction> findByTransactionType(
            TransactionType transactionType,
            Pageable pageable);

    Page<Transaction> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Instant startDate,
            Instant endDate,
            Pageable pageable);
}