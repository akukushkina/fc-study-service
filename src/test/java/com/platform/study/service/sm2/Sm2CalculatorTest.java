package com.platform.study.service.sm2;

import com.platform.study.service.model.sm2.Sm2Result;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class Sm2CalculatorTest {

    private static final float DELTA = 0.001f;

    private final Sm2Calculator calculator = new Sm2Calculator();

    @Test
    void newCardWithGoodRatingGetsOneDayInterval() {
        Sm2Result result = calculator.calculate(2.5f, 0, 4);

        assertThat(result.interval()).isEqualTo(1);
        assertThat(result.easeFactor()).isCloseTo(2.5f, within(DELTA));
    }

    @Test
    void perfectRatingMultipliesIntervalAndRaisesEaseFactor() {
        Sm2Result result = calculator.calculate(2.5f, 1, 5);

        assertThat(result.interval()).isEqualTo(3);
        assertThat(result.easeFactor()).isCloseTo(2.6f, within(DELTA));
    }

    @Test
    void lowestPassingRatingMultipliesIntervalAndLowersEaseFactor() {
        Sm2Result result = calculator.calculate(2.5f, 6, 3);

        assertThat(result.interval()).isEqualTo(15);
        assertThat(result.easeFactor()).isCloseTo(2.36f, within(DELTA));
    }

    @Test
    void failingRatingResetsIntervalAndKeepsEaseFactor() {
        Sm2Result result = calculator.calculate(2.36f, 15, 1);

        assertThat(result.interval()).isEqualTo(1);
        assertThat(result.easeFactor()).isCloseTo(2.36f, within(DELTA));
    }

    @Test
    void ratingTwoCountsAsFailure() {
        Sm2Result result = calculator.calculate(2.5f, 10, 2);

        assertThat(result.interval()).isEqualTo(1);
        assertThat(result.easeFactor()).isCloseTo(2.5f, within(DELTA));
    }

    @Test
    void blackoutRatingCountsAsFailure() {
        Sm2Result result = calculator.calculate(2.5f, 10, 0);

        assertThat(result.interval()).isEqualTo(1);
        assertThat(result.easeFactor()).isCloseTo(2.5f, within(DELTA));
    }

    @Test
    void easeFactorNeverDropsBelowFloor() {
        Sm2Result result = calculator.calculate(1.35f, 5, 3);

        assertThat(result.easeFactor()).isCloseTo(1.3f, within(DELTA));
    }

    @Test
    void rejectsRatingOutsideZeroToFive() {
        assertThatThrownBy(() -> calculator.calculate(2.5f, 6, 6)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.calculate(2.5f, 6, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nextReviewDateIsTodayPlusInterval() {
        Sm2Result result = calculator.calculate(2.5f, 6, 4);

        assertThat(result.nextReviewDate()).isEqualTo(LocalDate.now().plusDays(result.interval()));
    }
}
