package com.finova.banking.event.config;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.config.TopicBuilder;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.backoff.FixedBackOff;
@Configuration
@ConditionalOnProperty(name="finova.kafka.enabled", havingValue="true")
public class KafkaRecoveryConfig {
    @Bean NewTopic transactionDeadLetterTopic(@Value("${finova.kafka.topics.transactions-dlt}") String topic) {
        return TopicBuilder.name(topic).partitions(3).replicas(1).build();
    }
    @Bean CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String,String> template,
            @Value("${finova.kafka.topics.transactions-dlt}") String topic) {
        var recoverer = new DeadLetterPublishingRecoverer(template,
            (record, ex) -> new TopicPartition(topic, record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(2000L, 3L));
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }
}
