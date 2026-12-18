package com.finova.banking.event.scheduler;

import com.finova.banking.event.service.OutboxPublisherService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "finova.kafka.enabled",
        havingValue = "true"
)
public class OutboxPublisherScheduler {

    private static final int BATCH_SIZE = 20;

    private final OutboxPublisherService publisherService;

    @Scheduled(
        fixedDelayString =
            "${finova.kafka.outbox.poll-interval-ms:5000}"
    )
    public void publishPendingEvents() {

        try {
            for (int i = 0; i < BATCH_SIZE; i++) {

                if (!publisherService.publishNextEvent()) {
                    break;
                }
            }
        } catch (Exception ex) {
            log.error("Outbox polling failed", ex);
        }
    }
}
