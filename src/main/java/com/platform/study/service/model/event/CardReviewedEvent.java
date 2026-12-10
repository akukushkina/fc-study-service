package com.platform.study.service.model.event;

import lombok.Builder;

import java.time.Instant;

/** Published to the card.reviewed topic after each review is saved. */
@Builder
public record CardReviewedEvent(
        String eventType,
        String eventId,
        String traceId,
        String userId,
        String deckId,
        String sessionId,
        String cardId,
        int qualityRating,
        int newInterval,
        float newEaseFactor,
        Instant reviewedAt) {

    public static final String TYPE = "card.reviewed";
}