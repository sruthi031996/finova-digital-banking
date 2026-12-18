package com.finova.banking.event.service;

import com.finova.banking.event.model.BankingTransactionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationEventService {

    private final JdbcTemplate jdbcTemplate;

    @Transactional
    public void process(BankingTransactionEvent event) {

        String title = switch (event.eventType()) {
            case "DEPOSIT_COMPLETED" -> "Deposit successful";
            case "WITHDRAWAL_COMPLETED" -> "Withdrawal successful";
            case "TRANSFER_COMPLETED" -> "Transfer successful";
            default -> throw new IllegalArgumentException(
                    "Unsupported transaction event type");
        };

        String message = String.format(
                "%s: %s %s. Reference: %s",
                title,
                event.currency(),
                event.amount().toPlainString(),
                event.referenceNumber()
        );

        int inserted = jdbcTemplate.update("""
                INSERT INTO notifications (
                    event_id,
                    user_id,
                    transaction_id,
                    notification_type,
                    title,
                    message
                )
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (event_id) DO NOTHING
                """,
                event.eventId(),
                event.initiatedByUserId(),
                event.transactionId(),
                event.eventType(),
                title,
                message
        );

        if (inserted == 1) {
            log.info("Notification created for event: {}",
                    event.eventId());
        } else {
            log.debug("Duplicate notification event ignored: {}",
                    event.eventId());
        }
    }
}
