package com.platform.study.service.model.sm2;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import org.springframework.http.client.reactive.ClientHttpRequest;
import org.springframework.web.reactive.function.BodyInserter;

import java.time.LocalDate;

@Builder
public record Sm2UpdateRequest(@NotNull(message = "Ease factor is required")
                               Float easeFactor,

                               @NotNull(message = "Interval is required")
                               Integer interval,

                               @NotNull(message = "Next review date is required")
                               LocalDate nextReviewDate)  {
}
