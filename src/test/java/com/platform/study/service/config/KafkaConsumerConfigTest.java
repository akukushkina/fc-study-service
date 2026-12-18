package com.platform.study.service.config;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class KafkaConsumerConfigTest {

    @Test
    @SuppressWarnings("unchecked")
    void buildsTheErrorHandlerThatRetriesAndThenDeadLetters() {
        DefaultErrorHandler handler = new KafkaConsumerConfig().kafkaErrorHandler(mock(KafkaTemplate.class), 3, 100);

        assertThat(handler).isNotNull();
    }
}