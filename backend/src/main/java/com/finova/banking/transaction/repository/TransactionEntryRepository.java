package com.finova.banking.transaction.repository;

import com.finova.banking.transaction.entity.EntryType;
import com.finova.banking.transaction.entity.TransactionEntry;
import com.finova.banking.transaction.entity.TransactionType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;

@Repository
public interface TransactionEntryRepository
        extends JpaRepository<TransactionEntry, UUID> {

    List<TransactionEntry> findByTransaction_IdOrderByEntryTypeDesc(
            UUID transactionId);

    Optional<TransactionEntry> findByTransaction_IdAndAccount_Id(
            UUID transactionId,
            UUID accountId);

    Page<TransactionEntry> findByAccount_Id(
            UUID accountId,
            Pageable pageable);

    Page<TransactionEntry> findByAccount_IdAndEntryType(
            UUID accountId,
            EntryType entryType,
            Pageable pageable);

    Page<TransactionEntry> findByAccount_IdAndTransaction_TransactionType(
            UUID accountId,
            TransactionType transactionType,
            Pageable pageable);

    long countByTransaction_Id(
            UUID transactionId);

    long countByAccount_Id(
            UUID accountId);

    long countByAccount_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            UUID accountId,
            Instant startDate,
            Instant endDate);

    @Query("""
            SELECT e
            FROM TransactionEntry e
            JOIN e.transaction t
            WHERE e.account.id = :accountId
              AND e.createdAt >= :startDate
              AND e.createdAt < :endDate
              AND (
                  :transactionType IS NULL
                  OR t.transactionType = :transactionType
              )
            """)
    Page<TransactionEntry> findAccountHistory(
            @Param("accountId") UUID accountId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            @Param("transactionType") TransactionType transactionType,
            Pageable pageable);

    @Query("""
            SELECT e
            FROM TransactionEntry e
            WHERE e.account.id = :accountId
              AND e.createdAt >= :startDate
              AND e.createdAt < :endDate
            ORDER BY e.createdAt ASC, e.id ASC
            """)
    List<TransactionEntry> findStatementEntries(
            @Param("accountId") UUID accountId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate);

    @Query("""
            SELECT SUM(e.amount)
            FROM TransactionEntry e
            WHERE e.account.id = :accountId
            AND e.entryType = :entryType
            AND e.createdAt < :startDate
            """)
    BigDecimal sumAmountBeforeDate(
            @Param("accountId") UUID accountId,
            @Param("entryType") EntryType entryType,
            @Param("startDate") Instant startDate);
}