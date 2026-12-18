package com.platform.study.service.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;

@Document(collection = "reviews")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@CompoundIndex(def = "{'sessionId': 1, 'cardId': 1}", unique = true)
public class ReviewsEntity {
    @Id
    private String reviewId;
    private String sessionId;
    private String cardId;
    @Indexed
    private String userId;
    private int previousInterval;
    private float previousEaseFactor;
    private LocalDate nextReviewDate;
    private int qualityRating;
    private int newInterval;
    private float newEaseFactor;
    private Instant reviewedAt;
}
