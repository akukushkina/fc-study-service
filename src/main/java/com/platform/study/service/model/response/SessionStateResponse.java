package com.platform.study.service.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SessionStateResponse {
    private String sessionId;
    private String deckId;
    private String status;
    private Instant startedAt;
    private Instant completedAt;
    private int totalCards;
    private float avgQualityRating;
}
