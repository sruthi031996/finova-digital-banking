package com.finova.banking.transaction.idempotency;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;
import com.finova.banking.security.entity.User;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.repository.TransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionIdempotencyServiceTest {

        @Mock
        private TransactionRepository transactionRepository;

        @Mock
        private IdempotencyLockManager lockManager;

        private TransactionIdempotencyService service;

        private static final UUID USER_ID = UUID.fromString(
                        "aaaaaaaa-aaaa-aaaa-bbbb-bbbbbbbbbbbb");

        private static final UUID OTHER_USER_ID = UUID.fromString(
                        "cccccccc-cccc-cccc-dddd-dddddddddddd");

        private static final UUID IDEMPOTENCY_KEY = UUID.fromString(
                        "55555555-5555-5555-5555-555555555555");

        private static final String REQUEST_HASH = "a".repeat(64);

        @BeforeEach
        void setUp() {

                service = new TransactionIdempotencyService(
                                transactionRepository,
                                lockManager);
        }

        @Test
        void shouldReturnEmptyForNewIdempotencyKey() {

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.empty());

                Optional<Transaction> result = service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                assertThat(result).isEmpty();

                verify(lockManager).acquireLock(
                                USER_ID, IDEMPOTENCY_KEY);
        }

        @Test
        void shouldReturnOriginalTransactionForMatchingHash() {

                Transaction transaction = createTransaction(USER_ID, REQUEST_HASH);

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.of(transaction));

                Optional<Transaction> result = service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                assertThat(result).containsSame(transaction);
        }

        @Test
        void shouldRejectSameKeyWithDifferentHash() {

                Transaction transaction = createTransaction(USER_ID, "b".repeat(64));

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.of(transaction));

                assertThatThrownBy(() -> service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH))
                                .isInstanceOf(DuplicateResourceException.class)
                                .hasMessage(
                                                "Idempotency key has already been used "
                                                                + "with a different request");
        }

        @Test
        void shouldAcquireLockBeforeQueryingRepository() {

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.empty());

                service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                InOrder order = inOrder(
                                lockManager,
                                transactionRepository);

                order.verify(lockManager)
                                .acquireLock(USER_ID, IDEMPOTENCY_KEY);

                order.verify(transactionRepository)
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY);
        }

        @Test
        void shouldAllowDifferentUsersToReuseSameKey() {

                Transaction firstTransaction = createTransaction(USER_ID, REQUEST_HASH);

                String otherHash = "b".repeat(64);

                Transaction secondTransaction = createTransaction(OTHER_USER_ID, otherHash);

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.of(firstTransaction));

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                OTHER_USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.of(secondTransaction));

                Optional<Transaction> firstResult = service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                Optional<Transaction> secondResult = service.findExistingTransaction(
                                OTHER_USER_ID,
                                IDEMPOTENCY_KEY,
                                otherHash);

                assertThat(firstResult)
                                .containsSame(firstTransaction);

                assertThat(secondResult)
                                .containsSame(secondTransaction);

                assertThat(firstResult.orElseThrow().getId())
                                .isNotEqualTo(
                                                secondResult.orElseThrow().getId());

                verify(lockManager).acquireLock(
                                USER_ID, IDEMPOTENCY_KEY);

                verify(lockManager).acquireLock(
                                OTHER_USER_ID, IDEMPOTENCY_KEY);
        }

        @Test
        void shouldNotReplayAnotherUsersTransaction() {

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                OTHER_USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.empty());

                Optional<Transaction> result = service.findExistingTransaction(
                                OTHER_USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                assertThat(result).isEmpty();

                verify(transactionRepository)
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                OTHER_USER_ID, IDEMPOTENCY_KEY);

                verifyNoMoreInteractions(transactionRepository);
        }

        @Test
        void shouldNotSearchLegacyTransactions() {

                when(transactionRepository
                                .findByInitiatedByUser_IdAndIdempotencyKey(
                                                USER_ID, IDEMPOTENCY_KEY))
                                .thenReturn(Optional.empty());

                Optional<Transaction> result = service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH);

                assertThat(result).isEmpty();

                verify(transactionRepository, never())
                                .findByInitiatedByUserIsNullAndIdempotencyKey(
                                                IDEMPOTENCY_KEY);
        }

        @Test
        void shouldRejectNullUserId() {

                assertThatThrownBy(() -> service.findExistingTransaction(
                                null,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessage("User ID is required");

                verifyNoInteractions(
                                lockManager,
                                transactionRepository);
        }

        @Test
        void shouldRejectNullIdempotencyKey() {

                assertThatThrownBy(() -> service.findExistingTransaction(
                                USER_ID,
                                null,
                                REQUEST_HASH))
                                .isInstanceOf(BusinessRuleException.class)
                                .hasMessage("Idempotency key is required");

                verifyNoInteractions(
                                lockManager,
                                transactionRepository);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {
                        "invalid",
                        "123",
                        "not-a-valid-sha256-hash"
        })
        void shouldRejectInvalidRequestHash(String hash) {

                assertThatThrownBy(() -> service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                hash))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessage(
                                                "Invalid transaction request hash");

                verifyNoInteractions(
                                lockManager,
                                transactionRepository);
        }

        @Test
        void shouldRejectUppercaseHash() {

                assertThatThrownBy(() -> service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                "A".repeat(64)))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessage(
                                                "Invalid transaction request hash");

                verifyNoInteractions(
                                lockManager,
                                transactionRepository);
        }

        @Test
        void shouldNotQueryRepositoryWhenLockAcquisitionFails() {

                doThrow(new IllegalStateException("Lock failed"))
                                .when(lockManager)
                                .acquireLock(USER_ID, IDEMPOTENCY_KEY);

                assertThatThrownBy(() -> service.findExistingTransaction(
                                USER_ID,
                                IDEMPOTENCY_KEY,
                                REQUEST_HASH))
                                .isInstanceOf(IllegalStateException.class)
                                .hasMessage("Lock failed");

                verifyNoInteractions(transactionRepository);
        }

        private Transaction createTransaction(
                        UUID userId,
                        String hash) {

                User user = new User();
                user.setId(userId);

                Transaction transaction = new Transaction();

                transaction.setId(UUID.randomUUID());
                transaction.setInitiatedByUser(user);
                transaction.setIdempotencyKey(IDEMPOTENCY_KEY);
                transaction.setRequestHash(hash);

                return transaction;
        }
}