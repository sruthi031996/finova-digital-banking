package com.finova.banking.transaction.idempotency;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class IdempotencyLockManager {

    private final JdbcTemplate jdbcTemplate;

    @Transactional(propagation = Propagation.MANDATORY)
    public void acquireLock(UUID idempotencyKey) {

        Objects.requireNonNull(
                idempotencyKey,
                "Idempotency key is required");

        long lockKey = idempotencyKey.getMostSignificantBits()
                ^ idempotencyKey.getLeastSignificantBits();

        jdbcTemplate.query(
                "SELECT pg_advisory_xact_lock(?)",
                resultSet -> {
                    // Lock acquired.
                },
                lockKey);
    }
}