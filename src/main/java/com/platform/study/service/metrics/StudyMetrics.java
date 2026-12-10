package com.platform.study.service.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Business metrics of study-service, exported on /actuator/prometheus. With Prometheus naming:
 * study_sessions_started_total, study_sessions_completed_total, study_sessions_empty_total,
 * study_reviews_total{quality}, study_session_cards (summary of cards per completed session),
 * study_events_published_total{topic} and study_events_publish_failures_total{topic}.
 */
@Component
public class StudyMetrics {

    private final MeterRegistry registry;
    private final Counter sessionsStarted;
    private final Counter sessionsCompleted;
    private final Counter sessionsWithoutDueCards;
    private final DistributionSummary cardsPerSession;

    public StudyMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.sessionsStarted = Counter.builder("study.sessions.started")
                .description("Study sessions created").register(registry);
        this.sessionsCompleted = Counter.builder("study.sessions.completed")
                .description("Study sessions in which every card was reviewed").register(registry);
        this.sessionsWithoutDueCards = Counter.builder("study.sessions.empty")
                .description("Start requests for a deck without due cards (no session created)").register(registry);
        this.cardsPerSession = DistributionSummary.builder("study.session.cards")
                .description("Cards reviewed in a completed session").baseUnit("cards").register(registry);
    }

    public void sessionStarted() {
        sessionsStarted.increment();
    }

    public void noCardsDue() {
        sessionsWithoutDueCards.increment();
    }

    public void sessionCompleted(int cardsReviewed) {
        sessionsCompleted.increment();
        cardsPerSession.record(cardsReviewed);
    }

    /** One review; the quality rating (0-5) is a tag, so the rating distribution can be graphed. */
    public void reviewed(int qualityRating) {
        Counter.builder("study.reviews")
                .description("Card reviews submitted, by quality rating")
                .tag("quality", String.valueOf(qualityRating))
                .register(registry)
                .increment();
    }

    public void eventPublished(String topic) {
        Counter.builder("study.events.published").description("Events delivered to Kafka")
                .tag("topic", topic).register(registry).increment();
    }

    public void eventFailed(String topic) {
        Counter.builder("study.events.publish.failures").description("Events that could not be delivered to Kafka")
                .tag("topic", topic).register(registry).increment();
    }
}