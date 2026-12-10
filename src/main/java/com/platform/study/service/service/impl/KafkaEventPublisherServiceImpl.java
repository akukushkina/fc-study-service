package com.platform.study.service.service.impl;

import tools.jackson.databind.ObjectMapper;
import com.platform.study.service.metrics.StudyMetrics;
import com.platform.study.service.model.event.CardReviewedEvent;
import com.platform.study.service.model.event.SessionCompletedEvent;
import com.platform.study.service.service.EventPublisherService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class KafkaEventPublisherServiceImpl implements EventPublisherService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    // Boot's ObjectMapper: dates are written as ISO 8601 strings, as the event schema requires.
    private final ObjectMapper objectMapper;
    private final StudyMetrics metrics;
    private final String sessionCompletedTopic;
    private final String cardReviewedTopic;

    public KafkaEventPublisherServiceImpl(KafkaTemplate<String, String> kafkaTemplate,
                                          ObjectMapper objectMapper,
                                          StudyMetrics metrics,
                                          @Value("${fc.kafka.topics.session-completed}") String sessionCompletedTopic,
                                          @Value("${fc.kafka.topics.card-reviewed}") String cardReviewedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
        this.sessionCompletedTopic = sessionCompletedTopic;
        this.cardReviewedTopic = cardReviewedTopic;
    }

    @Override
    public void publishCardReviewed(CardReviewedEvent event) {
        send(cardReviewedTopic, event.userId(), event, event.eventId());
    }

    @Override
    public void publishSessionCompleted(SessionCompletedEvent event) {
        send(sessionCompletedTopic, event.userId(), event, event.eventId());
    }

    /**
     * Key is the userId, so events of one user stay ordered within a partition.
     * Retries with backoff are handled by the idempotent producer (see spring.kafka.producer in application.yml).
     */
    private void send(String topic, String key, Object payload, String eventId) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            kafkaTemplate.send(topic, key, json).whenComplete((result, ex) -> {
                if (ex != null) {
                    recordFailure(topic, eventId, ex);
                } else {
                    metrics.eventPublished(topic);
                    log.debug("Published event {} to {}", eventId, topic);
                }
            });
        } catch (Exception ex) {
            // Covers serialisation errors and send() failing directly, for example when
            // metadata cannot be fetched within max.block.ms.
            recordFailure(topic, eventId, ex);
        }
    }

    private void recordFailure(String topic, String eventId, Throwable ex) {
        metrics.eventFailed(topic);
        log.error("Failed to publish event {} to topic {}", eventId, topic, ex);
    }
}