package com.platform.study.service.service.impl;

import com.platform.study.service.model.response.SessionStateResponse;
import com.platform.study.service.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SessionServiceImpl implements SessionService {


    @Override
    public SessionStateResponse getSessionInfo(String userId, String sessionId) {
        return null;
    }
}
