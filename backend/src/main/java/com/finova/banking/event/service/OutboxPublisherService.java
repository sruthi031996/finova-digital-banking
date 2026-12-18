package com.finova.banking.event.service;

import com.finova.banking.event.entity.OutboxEvent;
import com.finova.banking.event.repository.OutboxEventRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxPublisherService {

    private static final int MAX_RETRIES = 10;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Transactional
    public boolean publishNextEvent() {

        List<OutboxEvent> events =
                outboxEventRepository.findPendingEventsForUpdate(1);

        if (events.isEmpty()) {
            return false;
        }

        OutboxEvent event = events.getFirst();

        try {
            kafkaTemplate.send(
                    event.getTopic(),
                    event.getAggregateId().toString(),
                    event.getPayload()
            ).get(15, TimeUnit.SECONDS);

            event.markPublished();

            log.info("Outbox event published: {}", event.getId());

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Outbox publishing interrupted", ex);

        } catch (Exception ex) {

            long delaySeconds = Math.min(
                    300L,
                    5L * (1L << Math.min(event.getRetryCount(), 6))
            );

            event.recordFailure(
                    ex.getClass().getSimpleName(),
                    MAX_RETRIES,
                    Instant.now().plusSeconds(delaySeconds)
            );

            log.warn(
                    "Outbox publishing failed. Event: {}, retries: {}, status: {}",
                    event.getId(),
                    event.getRetryCount(),
                    event.getStatus()
            );
        }

        outboxEventRepository.saveAndFlush(event);

        return true;
    }
}
