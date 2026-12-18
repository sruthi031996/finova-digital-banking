package com.finova.banking.event.consumer;

import com.finova.banking.event.model.BankingTransactionEvent;
import com.finova.banking.event.service.BankingEventParser;
import com.finova.banking.event.service.NotificationEventService;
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
public class NotificationEventConsumer {

    private final BankingEventParser eventParser;
    private final NotificationEventService notificationService;

    @KafkaListener(
            topics = "${finova.kafka.topics.transactions}",
            groupId = "finova-notification-service-v1"
    )
    public void consume(String payload) {

        BankingTransactionEvent event =
                eventParser.parse(payload);

        notificationService.process(event);
    }
}
