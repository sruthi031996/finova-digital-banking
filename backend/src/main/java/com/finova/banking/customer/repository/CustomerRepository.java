
package com.finova.banking.customer.repository;

import com.finova.banking.customer.entity.Customer;
import com.finova.banking.customer.entity.CustomerStatus;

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
public interface CustomerRepository
        extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Page<Customer> findByStatus(
            CustomerStatus status,
            Pageable pageable);

    Page<Customer> findByLastNameContainingIgnoreCase(
            String lastName,
            Pageable pageable);

    // Protect customer eligibility during transactions

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
            SELECT c
            FROM Customer c
            WHERE c.id = :customerId
            """)
    Optional<Customer> findByIdForShare(
            @Param("customerId") UUID customerId);
}
