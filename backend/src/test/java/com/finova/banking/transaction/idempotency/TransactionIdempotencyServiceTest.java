package com.finova.banking.transaction.idempotency;

import com.finova.banking.common.exception.BusinessRuleException;
import com.finova.banking.common.exception.DuplicateResourceException;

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

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.doThrow;

@ExtendWith(MockitoExtension.class)
class TransactionIdempotencyServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private IdempotencyLockManager lockManager;

    private TransactionIdempotencyService service;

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

        when(transactionRepository.findByIdempotencyKey(
                IDEMPOTENCY_KEY)).thenReturn(Optional.empty());

        Optional<Transaction> result = service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(result).isEmpty();

        verify(lockManager).acquireLock(IDEMPOTENCY_KEY);
    }

    @Test
    void shouldReturnOriginalTransactionForMatchingHash() {

        Transaction transaction = createTransaction(REQUEST_HASH);

        when(transactionRepository.findByIdempotencyKey(
                IDEMPOTENCY_KEY)).thenReturn(Optional.of(transaction));

        Optional<Transaction> result = service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        assertThat(result).containsSame(transaction);
    }

    @Test
    void shouldRejectSameKeyWithDifferentHash() {

        Transaction transaction = createTransaction("b".repeat(64));

        when(transactionRepository.findByIdempotencyKey(
                IDEMPOTENCY_KEY)).thenReturn(Optional.of(transaction));

        assertThatThrownBy(() -> service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                REQUEST_HASH))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage(
                        "Idempotency key has already been used with a different request");
    }

    @Test
    void shouldAcquireLockBeforeQueryingRepository() {

        when(transactionRepository.findByIdempotencyKey(
                IDEMPOTENCY_KEY)).thenReturn(Optional.empty());

        service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                REQUEST_HASH);

        InOrder order = inOrder(
                lockManager,
                transactionRepository);

        order.verify(lockManager)
                .acquireLock(IDEMPOTENCY_KEY);

        order.verify(transactionRepository)
                .findByIdempotencyKey(IDEMPOTENCY_KEY);
    }

    @Test
    void shouldRejectNullIdempotencyKey() {

        assertThatThrownBy(() -> service.findExistingTransaction(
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
                IDEMPOTENCY_KEY,
                hash))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid transaction request hash");

        verifyNoInteractions(
                lockManager,
                transactionRepository);
    }

    @Test
    void shouldRejectUppercaseHash() {

        assertThatThrownBy(() -> service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                "A".repeat(64))).isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(
                lockManager,
                transactionRepository);
    }

    @Test
    void shouldNotQueryRepositoryWhenLockAcquisitionFails() {

        doThrow(new IllegalStateException("Lock failed"))
                .when(lockManager)
                .acquireLock(IDEMPOTENCY_KEY);

        assertThatThrownBy(() -> service.findExistingTransaction(
                IDEMPOTENCY_KEY,
                REQUEST_HASH))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Lock failed");

        verifyNoInteractions(transactionRepository);
    }

    private Transaction createTransaction(String hash) {

        Transaction transaction = new Transaction();

        transaction.setId(UUID.randomUUID());
        transaction.setIdempotencyKey(IDEMPOTENCY_KEY);
        transaction.setRequestHash(hash);

        return transaction;
    }
}