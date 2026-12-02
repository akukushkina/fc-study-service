package com.platform.study.service.service.impl;

import com.platform.study.service.model.sm2.Sm2Result;
import com.platform.study.service.service.Sm2Service;
import com.platform.study.service.sm2.Sm2Calculator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class Sm2ServiceImpl implements Sm2Service {

    private final Sm2Calculator sm2Calculator;

    public Sm2ServiceImpl(Sm2Calculator sm2Calculator) {
        this.sm2Calculator = sm2Calculator;
    }

    @Override
    public Sm2Result getSm2Result(Float easeFactor, Integer interval, int qualityRating) {

        Sm2Result sm2Result = sm2Calculator.calculate(easeFactor, interval, qualityRating);
        log.info("Calculator results are: {}", sm2Result);

        return sm2Result;
    }
}
