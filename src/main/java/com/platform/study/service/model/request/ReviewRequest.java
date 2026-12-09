package com.platform.study.service.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReviewRequest {
    @NotBlank(message = "cardId is required")
    private String cardId;

    // Integer, not int: a missing field must be rejected, not read as 0 (a valid "blackout" rating).
    @NotNull(message = "qualityRating is required")
    @Min(value = 0, message = "qualityRating must be between 0 and 5")
    @Max(value = 5, message = "qualityRating must be between 0 and 5")
    private Integer qualityRating;
}
