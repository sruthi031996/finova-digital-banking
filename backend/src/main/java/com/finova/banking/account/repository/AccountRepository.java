package com.finova.banking.account.repository;

import com.finova.banking.account.entity.Account;
import com.finova.banking.account.entity.AccountStatus;
import com.finova.banking.account.entity.AccountType;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    Page<Account> findByCustomer_Id(
            UUID customerId,
            Pageable pageable);

    Page<Account> findByStatus(
            AccountStatus status,
            Pageable pageable);

    Page<Account> findByAccountType(
            AccountType accountType,
            Pageable pageable);

    Page<Account> findByStatusAndAccountType(
            AccountStatus status,
            AccountType accountType,
            Pageable pageable);

    Page<Account> findByCustomer_IdAndStatus(
            UUID customerId,
            AccountStatus status,
            Pageable pageable);

    long countByCustomer_Id(UUID customerId);

    // Pessimistic locking for financial operations

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Account a
            WHERE a.id = :accountId
            """)
    Optional<Account> findByIdForUpdate(
            @Param("accountId") UUID accountId);

    @Query("""
            SELECT a.customer.id
            FROM Account a
            WHERE a.id = :accountId
            """)
    Optional<UUID> findCustomerIdByAccountId(
            @Param("accountId") UUID accountId);

    @Query("""
            SELECT a.customer.id
            FROM Account a
            WHERE a.accountNumber = :accountNumber
            """)
    Optional<UUID> findCustomerIdByAccountNumber(
            @Param("accountNumber") String accountNumber);
}
