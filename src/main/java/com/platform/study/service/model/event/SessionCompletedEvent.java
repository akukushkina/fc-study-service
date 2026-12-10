package com.platform.study.service.model.event;

import lombok.Builder;

import java.time.Instant;

/** Published to the study.session.completed topic when the last card of a session is reviewed. */
@Builder
public record SessionCompletedEvent(
        String eventType,
        String eventId,
        String traceId,
        String userId,
        String deckId,
        String sessionId,
        long durationSeconds,
        int totalCardsReviewed,
        float avgQualityRating,
        Instant completedAt) {

    public static final String TYPE = "study.session.completed";
}