package com.finova.banking.event.service;

import com.finova.banking.event.model.BankingTransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditEventService {

    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public void process(
            BankingTransactionEvent event,
            String payload) {

        int inserted = jdbcTemplate.update("""
                INSERT INTO audit_events (
                    event_id,
                    transaction_id,
                    event_type,
                    initiated_by_user_id,
                    payload,
                    occurred_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (event_id) DO NOTHING
                """,
                event.eventId(),
                event.transactionId(),
                event.eventType(),
                event.initiatedByUserId(),
                payload,
                Timestamp.from(event.occurredAt())
        );

        if (inserted == 1) {
            log.info("Audit record created for event: {}",
                    event.eventId());
        } else {
            log.debug("Duplicate audit event ignored: {}",
                    event.eventId());
        }
    }
}
