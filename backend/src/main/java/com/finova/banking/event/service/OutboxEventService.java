package com.finova.banking.event.service;

import com.finova.banking.event.entity.OutboxEvent;
import com.finova.banking.event.model.BankingTransactionEvent;
import com.finova.banking.event.repository.OutboxEventRepository;
import com.finova.banking.transaction.entity.Transaction;
import com.finova.banking.transaction.entity.TransactionStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.util.Objects;
import java.util.UUID;

@Service
public class OutboxEventService {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;
    private final String topic;

    public OutboxEventService(OutboxEventRepository repository,
                              ObjectMapper objectMapper,
                              @Value("${finova.kafka.topics.transactions}") String topic) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCompletedTransaction(Transaction transaction) {
        if (transaction.getStatus() != TransactionStatus.COMPLETED) {
            throw new IllegalArgumentException("Only completed transactions can produce events");
        }
        UUID eventId = UUID.randomUUID();
        UUID transactionId = Objects.requireNonNull(transaction.getId());
        String eventType = transaction.getTransactionType().name() + "_COMPLETED";
        BankingTransactionEvent event = new BankingTransactionEvent(
                eventId, 1, eventType, transactionId, transaction.getReferenceNumber(),
                transaction.getSourceAccount() == null ? null : transaction.getSourceAccount().getId(),
                transaction.getDestinationAccount() == null ? null : transaction.getDestinationAccount().getId(),
                transaction.getAmount(), transaction.getCurrency(),
                Objects.requireNonNull(transaction.getInitiatedByUser().getId()),
                Objects.requireNonNull(transaction.getCreatedAt()));
        OutboxEvent outbox = new OutboxEvent();
        outbox.setId(eventId);
        outbox.setAggregateId(transactionId);
        outbox.setEventType(eventType);
        outbox.setTopic(topic);
        outbox.setPayload(objectMapper.writeValueAsString(event));
        repository.saveAndFlush(outbox);
    }
}
