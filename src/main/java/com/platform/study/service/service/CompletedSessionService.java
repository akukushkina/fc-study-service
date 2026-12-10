package com.platform.study.service.service;

import com.platform.study.service.model.response.CompletedSessionsPage;

import java.time.Instant;

public interface CompletedSessionService {

    /** Sessions completed in [from, to), oldest first, one page at a time. */
    CompletedSessionsPage findCompleted(Instant from, Instant to, int page, int pageSize);
}