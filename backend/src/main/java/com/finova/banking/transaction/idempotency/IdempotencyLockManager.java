package com.finova.banking.transaction.idempotency;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class IdempotencyLockManager {

    private final JdbcTemplate jdbcTemplate;

    @Transactional(propagation = Propagation.MANDATORY)
    public void acquireLock(
            UUID userId,
            UUID idempotencyKey) {

        Objects.requireNonNull(userId, "User ID is required");
        Objects.requireNonNull(
                idempotencyKey,
                "Idempotency key is required");

        long lockKey = generateLockKey(
                userId,
                idempotencyKey);

        jdbcTemplate.query(
                "SELECT pg_advisory_xact_lock(?)",
                preparedStatement -> preparedStatement.setLong(1, lockKey),
                resultSet -> null);
    }

    private long generateLockKey(
            UUID userId,
            UUID idempotencyKey) {

        ByteBuffer buffer = ByteBuffer.allocate(32);

        buffer.putLong(userId.getMostSignificantBits());
        buffer.putLong(userId.getLeastSignificantBits());

        buffer.putLong(
                idempotencyKey.getMostSignificantBits());

        buffer.putLong(
                idempotencyKey.getLeastSignificantBits());

        try {

            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(buffer.array());

            return ByteBuffer.wrap(hash).getLong();

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "Unable to generate idempotency lock key",
                    ex);
        }
    }
}