package com.platform.study.service.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReviewResponse {
    private String reviewId;
    private String cardId;
    private String userId;
    private LocalDate nextReviewDate;
    private int qualityRating;
    private int newInterval;
    private float newEaseFactor;
    private String sessionStatus;
}
