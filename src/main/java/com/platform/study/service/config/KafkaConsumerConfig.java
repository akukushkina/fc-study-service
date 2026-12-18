package com.platform.study.service.config;

import com.platform.study.service.exception.InvalidEventException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaConsumerConfig {

    /**
     * A failed record is retried with exponential backoff and then published to "<topic>.DLT".
     * Unparseable payloads go to the DLT at once, because retrying cannot fix them.
     * Boot picks this bean up for the @KafkaListener containers.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate,
                                                 @Value("${fc.kafka.retry.max-attempts:3}") int maxAttempts,
                                                 @Value("${fc.kafka.retry.initial-interval-ms:500}") long initialIntervalMs) {
        // Partition -1 lets the producer choose, so the DLT may have a different partition count.
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> new TopicPartition(record.topic() + ".DLT", -1));

        ExponentialBackOff backOff = new ExponentialBackOff(initialIntervalMs, 2.0);
        backOff.setMaxAttempts(maxAttempts);
        backOff.setMaxInterval(initialIntervalMs * 10);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}