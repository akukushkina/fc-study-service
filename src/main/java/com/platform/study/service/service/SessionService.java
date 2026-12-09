package com.platform.study.service.service;

import com.platform.study.service.model.response.SessionStateResponse;
import jakarta.validation.constraints.NotBlank;

public interface SessionService {
    SessionStateResponse getSessionInfo(String userId, String sessionId);
}
