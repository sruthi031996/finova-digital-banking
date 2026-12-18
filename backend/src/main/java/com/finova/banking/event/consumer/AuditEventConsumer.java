package com.finova.banking.event.consumer;

import com.finova.banking.event.model.BankingTransactionEvent;
import com.finova.banking.event.service.BankingEventParser;
import com.finova.banking.event.service.AuditEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "finova.kafka.enabled",
        havingValue = "true"
)
public class AuditEventConsumer {

    private final BankingEventParser eventParser;
    private final AuditEventService auditService;

    @KafkaListener(
            topics = "${finova.kafka.topics.transactions}",
            groupId = "finova-audit-service-v1"
    )
    public void consume(String payload) {

        BankingTransactionEvent event =
                eventParser.parse(payload);

        auditService.process(event, payload);
    }
}
