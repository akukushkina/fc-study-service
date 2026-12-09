package com.platform.study.service.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SessionStateResponse {
    private String status;
    private LocalDate startedAt;
    private LocalDate completedAt;
    private int totalCards;
    private int avgQualityRating;
}
