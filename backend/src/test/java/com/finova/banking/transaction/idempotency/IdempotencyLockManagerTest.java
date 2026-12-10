package com.finova.banking.transaction.idempotency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.sql.PreparedStatement;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyLockManagerTest {

        @Mock
        private JdbcTemplate jdbcTemplate;

        @Mock
        private PreparedStatement preparedStatement;

        private IdempotencyLockManager lockManager;

        private static final UUID USER_ID = UUID.fromString(
                        "aaaaaaaa-aaaa-aaaa-bbbb-bbbbbbbbbbbb");

        private static final UUID OTHER_USER_ID = UUID.fromString(
                        "cccccccc-cccc-cccc-dddd-dddddddddddd");

        private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
                        "11111111-1111-1111-2222-222222222222");

        private static final UUID OTHER_IDEMPOTENCY_KEY = UUID.fromString(
                        "33333333-3333-3333-4444-444444444444");

        private static final String LOCK_SQL = "SELECT pg_advisory_xact_lock(?)";

        @BeforeEach
        void setUp() {

                lockManager = new IdempotencyLockManager(jdbcTemplate);
        }

        @Test
        void shouldAcquirePostgresAdvisoryLock() throws Exception {

                mockDatabaseLock();

                lockManager.acquireLock(USER_ID, IDEMPOTENCY_KEY);

                long expectedLockKey = calculateExpectedLockKey(USER_ID, IDEMPOTENCY_KEY);

                verify(preparedStatement).setLong(1, expectedLockKey);

                verify(jdbcTemplate).query(
                                eq(LOCK_SQL),
                                any(PreparedStatementSetter.class),
                                any(ResultSetExtractor.class));
        }

        @Test
        void shouldGenerateSameLockKeyForSameUserAndKey()
                        throws Exception {

                mockDatabaseLock();

                lockManager.acquireLock(USER_ID, IDEMPOTENCY_KEY);
                lockManager.acquireLock(USER_ID, IDEMPOTENCY_KEY);

                long expectedLockKey = calculateExpectedLockKey(USER_ID, IDEMPOTENCY_KEY);

                verify(preparedStatement, times(2))
                                .setLong(1, expectedLockKey);

                verify(jdbcTemplate, times(2)).query(
                                eq(LOCK_SQL),
                                any(PreparedStatementSetter.class),
                                any(ResultSetExtractor.class));
        }

        @Test
        void shouldGenerateDifferentLockKeysForDifferentUsers()
                        throws Exception {

                mockDatabaseLock();

                lockManager.acquireLock(USER_ID, IDEMPOTENCY_KEY);

                lockManager.acquireLock(
                                OTHER_USER_ID, IDEMPOTENCY_KEY);

                long firstLockKey = calculateExpectedLockKey(
                                USER_ID, IDEMPOTENCY_KEY);

                long secondLockKey = calculateExpectedLockKey(
                                OTHER_USER_ID, IDEMPOTENCY_KEY);

                assertThat(firstLockKey)
                                .isNotEqualTo(secondLockKey);

                verify(preparedStatement).setLong(1, firstLockKey);
                verify(preparedStatement).setLong(1, secondLockKey);
        }

        @Test
        void shouldGenerateDifferentLockKeysForDifferentIdempotencyKeys()
                        throws Exception {

                mockDatabaseLock();

                lockManager.acquireLock(USER_ID, IDEMPOTENCY_KEY);

                lockManager.acquireLock(
                                USER_ID, OTHER_IDEMPOTENCY_KEY);

                long firstLockKey = calculateExpectedLockKey(
                                USER_ID, IDEMPOTENCY_KEY);

                long secondLockKey = calculateExpectedLockKey(
                                USER_ID, OTHER_IDEMPOTENCY_KEY);

                assertThat(firstLockKey)
                                .isNotEqualTo(secondLockKey);

                verify(preparedStatement).setLong(1, firstLockKey);
                verify(preparedStatement).setLong(1, secondLockKey);
        }

        @Test
        void shouldRejectNullIdempotencyKey() {

                assertThatThrownBy(
                                () -> lockManager.acquireLock(USER_ID, null))
                                .isInstanceOf(NullPointerException.class)
                                .hasMessage("Idempotency key is required");

                verifyNoInteractions(jdbcTemplate);
        }

        @Test
        void shouldRejectNullUserId() {

                assertThatThrownBy(
                                () -> lockManager.acquireLock(
                                                null, IDEMPOTENCY_KEY))
                                .isInstanceOf(NullPointerException.class)
                                .hasMessage("User ID is required");

                verifyNoInteractions(jdbcTemplate);
        }

        @Test
        void shouldPropagateDatabaseFailure() {

                when(jdbcTemplate.query(
                                eq(LOCK_SQL),
                                any(PreparedStatementSetter.class),
                                any(ResultSetExtractor.class)))
                                .thenThrow(new DataAccessResourceFailureException(
                                                "Database unavailable"));

                assertThatThrownBy(
                                () -> lockManager.acquireLock(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .isInstanceOf(
                                                DataAccessResourceFailureException.class)
                                .hasMessage("Database unavailable");
        }

        private void mockDatabaseLock() {

                doAnswer(invocation -> {

                        PreparedStatementSetter setter = invocation.getArgument(1);

                        setter.setValues(preparedStatement);

                        return null;

                }).when(jdbcTemplate).query(
                                eq(LOCK_SQL),
                                any(PreparedStatementSetter.class),
                                any(ResultSetExtractor.class));
        }

        private long calculateExpectedLockKey(
                        UUID userId,
                        UUID idempotencyKey) throws Exception {

                ByteBuffer buffer = ByteBuffer.allocate(32);

                buffer.putLong(userId.getMostSignificantBits());
                buffer.putLong(userId.getLeastSignificantBits());

                buffer.putLong(
                                idempotencyKey.getMostSignificantBits());

                buffer.putLong(
                                idempotencyKey.getLeastSignificantBits());

                byte[] hash = MessageDigest
                                .getInstance("SHA-256")
                                .digest(buffer.array());

                return ByteBuffer.wrap(hash).getLong();
        }
}