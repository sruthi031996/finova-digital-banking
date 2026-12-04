package com.finova.banking.transaction.idempotency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class IdempotencyLockManagerTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private IdempotencyLockManager lockManager;

    private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
            "11111111-1111-1111-2222-222222222222");

    @BeforeEach
    void setUp() {

        lockManager = new IdempotencyLockManager(
                jdbcTemplate);
    }

    @Test
    void shouldAcquirePostgresAdvisoryLock() {

        lockManager.acquireLock(IDEMPOTENCY_KEY);

        long expectedLockKey = IDEMPOTENCY_KEY.getMostSignificantBits()
                ^ IDEMPOTENCY_KEY.getLeastSignificantBits();

        verify(jdbcTemplate).query(
                eq("SELECT pg_advisory_xact_lock(?)"),
                any(RowCallbackHandler.class),
                eq(expectedLockKey));
    }

    @Test
    void shouldGenerateSameLockKeyForSameUuid() {

        lockManager.acquireLock(IDEMPOTENCY_KEY);
        lockManager.acquireLock(IDEMPOTENCY_KEY);

        long expectedLockKey = IDEMPOTENCY_KEY.getMostSignificantBits()
                ^ IDEMPOTENCY_KEY.getLeastSignificantBits();

        verify(jdbcTemplate, times(2)).query(
                eq("SELECT pg_advisory_xact_lock(?)"),
                any(RowCallbackHandler.class),
                eq(expectedLockKey));
    }

    @Test
    void shouldRejectNullIdempotencyKey() {

        assertThatThrownBy(
                () -> lockManager.acquireLock(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Idempotency key is required");

        verifyNoInteractions(jdbcTemplate);
    }
}