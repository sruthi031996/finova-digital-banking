package com.finova.banking.event.service;

import com.finova.banking.account.entity.Account;
import com.finova.banking.event.entity.OutboxEvent;
import com.finova.banking.event.model.BankingTransactionEvent;
import com.finova.banking.event.repository.OutboxEventRepository;
import com.finova.banking.security.entity.User;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxEventServiceTest {
    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final OutboxEventService service = new OutboxEventService(repository, mapper, "finova.transactions.v1");

    @ParameterizedTest
    @EnumSource(TransactionType.class)
    void recordsCompletedEvent(TransactionType type) {
        Transaction transaction = new Transaction();
        transaction.setId(UUID.randomUUID());
        transaction.setTransactionType(type);
        transaction.setReferenceNumber("TXN100000000001");
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setCreatedAt(Instant.parse("2026-12-17T00:00:00Z"));
        User user = new User();
        user.setId(UUID.randomUUID());
        transaction.setInitiatedByUser(user);
        Account source = new Account();
        source.setId(UUID.randomUUID());
        Account destination = new Account();
        destination.setId(UUID.randomUUID());
        if (type != TransactionType.DEPOSIT) transaction.setSourceAccount(source);
        if (type != TransactionType.WITHDRAWAL) transaction.setDestinationAccount(destination);
        service.recordCompletedTransaction(transaction);
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).saveAndFlush(captor.capture());
        OutboxEvent row = captor.getValue();
        BankingTransactionEvent event = mapper.readValue(row.getPayload(), BankingTransactionEvent.class);
        assertThat(row.getStatus()).isEqualTo(OutboxEvent.Status.PENDING);
        assertThat(row.getTopic()).isEqualTo("finova.transactions.v1");
        assertThat(row.getAggregateId()).isEqualTo(transaction.getId());
        assertThat(row.getEventType()).isEqualTo(type.name() + "_COMPLETED");
        assertThat(event.eventId()).isEqualTo(row.getId());
        assertThat(event.eventType()).isEqualTo(row.getEventType());
        assertThat(event.schemaVersion()).isEqualTo(1);
        assertThat(event.transactionId()).isEqualTo(transaction.getId());
        assertThat(event.amount()).isEqualByComparingTo(transaction.getAmount());
        assertThat(event.initiatedByUserId()).isEqualTo(user.getId());
        assertThat(event.occurredAt()).isEqualTo(transaction.getCreatedAt());
        assertThat(event.sourceAccountId()).isEqualTo(type == TransactionType.DEPOSIT ? null : source.getId());
        assertThat(event.destinationAccountId()).isEqualTo(type == TransactionType.WITHDRAWAL ? null : destination.getId());
    }

    @Test
    void rejectsNonCompletedTransaction() {
        Transaction transaction = new Transaction();
        transaction.setStatus(null);
        assertThatThrownBy(() -> service.recordCompletedTransaction(transaction)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }
}
