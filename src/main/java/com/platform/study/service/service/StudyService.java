package com.platform.study.service.service;

import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.model.response.SessionStateResponse;

public interface StudyService {
    SessionResponse fetchDueCards(String userId, SessionRequest sessionRequest);

    SessionStateResponse getSession(String userId, String sessionId);
}
