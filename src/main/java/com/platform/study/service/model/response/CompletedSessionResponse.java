package com.platform.study.service.model.response;

import lombok.Builder;

import java.time.Instant;

@Builder
public record CompletedSessionResponse(
        String sessionId,
        String userId,
        String deckId,
        Instant completedAt,
        int totalCards,
        float avgQualityRating) {
}