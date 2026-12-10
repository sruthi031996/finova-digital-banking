package com.finova.banking.transaction.repository;

import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, UUID> {

    Optional<Transaction> findByReferenceNumber(
            String referenceNumber);

    boolean existsByReferenceNumber(
            String referenceNumber);

    Optional<Transaction> findByInitiatedByUser_IdAndIdempotencyKey(
            UUID userId,
            UUID idempotencyKey);

    boolean existsByInitiatedByUser_IdAndIdempotencyKey(
            UUID userId,
            UUID idempotencyKey);

    Optional<Transaction> findByInitiatedByUserIsNullAndIdempotencyKey(
            UUID idempotencyKey);

    long countByInitiatedByUser_Id(UUID userId);

    Page<Transaction> findByTransactionType(
            TransactionType transactionType,
            Pageable pageable);

    Page<Transaction> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Instant startDate,
            Instant endDate,
            Pageable pageable);

    @Query("""
            SELECT COUNT(t)
            FROM Transaction t
            LEFT JOIN t.sourceAccount source
            LEFT JOIN t.destinationAccount destination
            WHERE t.id = :transactionId
            AND (
                source.customer.id = :customerId
                OR destination.customer.id = :customerId
            )
            """)
    long countOwnedTransactionById(
            @Param("transactionId") UUID transactionId,
            @Param("customerId") UUID customerId);

    @Query("""
            SELECT COUNT(t)
            FROM Transaction t
            LEFT JOIN t.sourceAccount source
            LEFT JOIN t.destinationAccount destination
            WHERE t.referenceNumber = :referenceNumber
            AND (
                source.customer.id = :customerId
                OR destination.customer.id = :customerId
            )
            """)
    long countOwnedTransactionByReference(
            @Param("referenceNumber") String referenceNumber,
            @Param("customerId") UUID customerId);

}