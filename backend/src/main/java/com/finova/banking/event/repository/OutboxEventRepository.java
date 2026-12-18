package com.finova.banking.event.repository;

import com.finova.banking.event.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, UUID> {

    @Query(value = """
            SELECT *
            FROM outbox_events
            WHERE status = 'PENDING'
              AND next_attempt_at <= NOW()
            ORDER BY next_attempt_at, created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> findPendingEventsForUpdate(
            @Param("batchSize") int batchSize);

    List<OutboxEvent> findByAggregateId(UUID aggregateId);

    long countByStatus(OutboxEvent.Status status);

    boolean existsByAggregateIdAndEventType(
            UUID aggregateId,
            String eventType);
}