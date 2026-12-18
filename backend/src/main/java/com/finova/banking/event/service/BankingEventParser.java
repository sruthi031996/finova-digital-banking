package com.finova.banking.event.service;

import com.finova.banking.event.model.BankingTransactionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class BankingEventParser {

    private final ObjectMapper objectMapper;

    private static final Set<String> SUPPORTED_TYPES = Set.of(
            "DEPOSIT_COMPLETED",
            "WITHDRAWAL_COMPLETED",
            "TRANSFER_COMPLETED"
    );

    public BankingTransactionEvent parse(String payload) {

        BankingTransactionEvent event;

        try {
            event = objectMapper.readValue(
                    payload,
                    BankingTransactionEvent.class
            );
        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Invalid banking event payload", ex);
        }

        if (event == null
                || event.schemaVersion() != 1
                || event.eventId() == null
                || event.transactionId() == null
                || event.initiatedByUserId() == null
                || event.occurredAt() == null
                || event.referenceNumber() == null
                || event.referenceNumber().isBlank()
                || event.eventType() == null
                || !SUPPORTED_TYPES.contains(event.eventType())
                || event.amount() == null
                || event.amount().signum() <= 0
                || !"USD".equals(event.currency())) {

            throw new IllegalArgumentException(
                    "Invalid or unsupported banking event");
        }

        return event;
    }
}
