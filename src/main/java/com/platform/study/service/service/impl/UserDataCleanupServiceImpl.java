package com.platform.study.service.service.impl;

import com.platform.study.service.repository.ReviewRepository;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.UserDataCleanupService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class UserDataCleanupServiceImpl implements UserDataCleanupService {

    private final ReviewRepository reviewRepository;
    private final SessionRepository sessionRepository;
    private final MeterRegistry meterRegistry;

    public UserDataCleanupServiceImpl(ReviewRepository reviewRepository, SessionRepository sessionRepository, MeterRegistry meterRegistry) {
        this.reviewRepository = reviewRepository;
        this.sessionRepository = sessionRepository;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public void deleteUserData(String userId) {
        record("reviews", reviewRepository.deleteByUserId(userId));
        record("sessions", sessionRepository.deleteByUserId(userId));
    }

    private void record(String collection, long deleted) {
        meterRegistry.counter("userdata.deleted", "collection", collection).increment(deleted);
        log.info("Deleted {} documents from {} for a deleted account", deleted, collection);
    }
}