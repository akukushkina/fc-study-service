package com.platform.study.service.service;

import com.platform.study.service.model.sm2.Sm2Result;

public interface Sm2Service {
    Sm2Result getSm2Result(Float easeFactor, Integer interval, int qualityRating);
}
