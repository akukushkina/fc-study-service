package com.platform.study.service.sm2;

import com.platform.study.service.model.sm2.Sm2Result;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

//Quality 3 to 5: the next gap is the old gap times the ease factor, and the ease factor moves a little.
//Quality 0 to 2: the card comes back tomorrow, and the ease factor stays the same.
//Every time: the next review date is today plus that gap.
@Component
public class Sm2Calculator {

    private static final float MIN_EASE_FACTOR = 1.3f;

    public Sm2Result calculate(float easeFactor, int interval, int quality) {

        int newInterval;
        float newEaseFactor;

        if (quality >= 3) {
            newInterval = Math.max(1, Math.round(interval * easeFactor));
            newEaseFactor = Math.max(MIN_EASE_FACTOR, calculateEaseFactor(easeFactor, quality));
        } else {
            newInterval = 1;
            newEaseFactor = easeFactor;
        }

        return new Sm2Result(newEaseFactor, newInterval, LocalDate.now().plusDays(newInterval));
    }

    private float calculateEaseFactor(float easeFactor, int quality) {

        float ef;

        ef = (float) (easeFactor + (0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02)));

        return ef;

    }
}
