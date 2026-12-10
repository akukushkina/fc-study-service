package com.platform.study.service.service.impl;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ValidationException;
import com.platform.study.service.model.response.CompletedSessionResponse;
import com.platform.study.service.model.response.CompletedSessionsPage;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.CompletedSessionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;

import static com.platform.study.service.util.ApplicationConstant.SESSION_COMPLETED;

@Service
public class CompletedSessionServiceImpl implements CompletedSessionService {

    private final SessionRepository sessionRepository;

    public CompletedSessionServiceImpl(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    @Override
    public CompletedSessionsPage findCompleted(Instant from, Instant to, int page, int pageSize) {
        if (!from.isBefore(to)) {
            throw new ValidationException("'from' must be before 'to'");
        }

        // The second sort key keeps paging stable when sessions complete at the same instant.
        PageRequest pageRequest = PageRequest.of(page, pageSize, Sort.by("completedAt", "sessionId"));
        Page<SessionEntity> sessions = sessionRepository.findByStatusCompletedBetween(SESSION_COMPLETED, from, to, pageRequest);

        return CompletedSessionsPage.builder()
                .content(sessions.getContent().stream().map(CompletedSessionServiceImpl::toResponse).toList())
                .page(sessions.getNumber())
                .pageSize(sessions.getSize())
                .last(sessions.isLast())
                .build();
    }

    private static CompletedSessionResponse toResponse(SessionEntity session) {
        return CompletedSessionResponse.builder()
                .sessionId(session.getSessionId())
                .userId(session.getUserId())
                .deckId(session.getDeckId())
                .completedAt(session.getCompletedAt())
                .totalCards(session.getTotalCards())
                .avgQualityRating(session.getAvgQualityRating())
                .build();
    }
}