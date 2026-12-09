package com.platform.study.service.service;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.repository.SessionRepository;
import org.springframework.stereotype.Component;

/**
 * Loads a session and checks that it belongs to the calling user.
 * Used by every endpoint that takes a sessionId, so the 404/403 rules live in one place.
 */
@Component
public class SessionAccessGuard {

    private final SessionRepository sessionRepository;

    public SessionAccessGuard(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public SessionEntity getOwnedSession(String sessionId, String userId) {
        SessionEntity session = sessionRepository.findById(sessionId).orElseThrow(() ->
                new ResourceNotFoundException("No session found for sessionId: " + sessionId));

        if (!session.getUserId().equals(userId)) {
            throw new ForbiddenException("This session does not belong to user: " + userId);
        }
        return session;
    }
}
