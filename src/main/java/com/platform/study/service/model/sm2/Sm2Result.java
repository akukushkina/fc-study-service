package com.platform.study.service.model.sm2;


import java.time.LocalDate;

public record Sm2Result (
        float easeFactor,
        int interval,
        LocalDate nextReviewDate
) {}
