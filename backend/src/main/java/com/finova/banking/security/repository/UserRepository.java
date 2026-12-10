package com.finova.banking.security.repository;

import com.finova.banking.security.entity.User;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    @EntityGraph(attributePaths = { "roles", "customer" })
    Optional<User> findByEmailIgnoreCase(String email);

    @Query("SELECT u.id FROM User u WHERE lower(u.email) = lower(:email)")
    Optional<UUID> findUserIdByEmail(@Param("email") String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByCustomer_Id(UUID customerId);

    boolean existsByCustomer_Id(UUID customerId);

    @EntityGraph(attributePaths = { "roles", "customer" })
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdWithRoles(
            @Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(
            @Param("userId") UUID userId);
}
