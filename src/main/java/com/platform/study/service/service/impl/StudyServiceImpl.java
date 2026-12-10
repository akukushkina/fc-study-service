package com.platform.study.service.service.impl;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.mapper.StudyMapper;
import com.platform.study.service.metrics.StudyMetrics;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.model.response.SessionStateResponse;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.DeckServiceClientService;
import com.platform.study.service.service.SessionAccessGuard;
import com.platform.study.service.service.StudyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.platform.study.service.util.ApplicationConstant.MAX_CARDS_PER_SESSION;
import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;

@Service
@Slf4j
public class StudyServiceImpl implements StudyService {

    private final DeckServiceClientService deckServiceClient;
    private final SessionRepository sessionRepository;
    private final SessionAccessGuard sessionAccessGuard;
    private final StudyMapper studyMapper;
    private final StudyMetrics metrics;

    public StudyServiceImpl(DeckServiceClientService deckServiceClient,
                            SessionRepository sessionRepository,
                            SessionAccessGuard sessionAccessGuard,
                            StudyMapper studyMapper,
                            StudyMetrics metrics) {
        this.metrics = metrics;
        this.deckServiceClient = deckServiceClient;
        this.sessionRepository = sessionRepository;
        this.sessionAccessGuard = sessionAccessGuard;
        this.studyMapper = studyMapper;
    }

    @Override
    public SessionResponse fetchDueCards(String userId, SessionRequest sessionRequest) {
        String deckId = sessionRequest.getDeckId();

        DeckOwnerResponse owner = deckServiceClient.getDeckOwner(deckId);
        log.info("deck-card-service returned owner={} for deck={}, requesting userId={}", owner.getUserId(), deckId, userId);

        if (!userId.equals(owner.getUserId())) {
            throw new ForbiddenException("Deck " + deckId + " does not belong to user: " + userId);
        }

        List<DueCard> dueCards = deckServiceClient.getDueCards(deckId, MAX_CARDS_PER_SESSION);

        // Flow 1: no due cards is a normal outcome, not an error. No session is created.
        if (dueCards.isEmpty()) {
            metrics.noCardsDue();
            return SessionResponse.builder()
                    .dueCards(List.of())
                    .message("No cards due for deck: " + deckId)
                    .build();
        }

        List<String> cardIds = dueCards.stream().map(DueCard::getId).toList();

        SessionEntity sessionEntity = SessionEntity.builder()
                .sessionId(UUID.randomUUID().toString())
                .userId(userId)
                .deckId(deckId)
                .cardIds(cardIds)
                .status(SESSION_ACTIVE)
                .startedAt(Instant.now())
                .totalCards(cardIds.size())
                .avgQualityRating(0.0f)
                .build();

        SessionEntity saved = sessionRepository.save(sessionEntity);
        metrics.sessionStarted();

        return SessionResponse.builder()
                .sessionId(saved.getSessionId())
                .dueCards(dueCards)
                .build();
    }

    @Override
    public SessionStateResponse getSession(String userId, String sessionId) {
        return studyMapper.mapToSessionStateResponse(sessionAccessGuard.getOwnedSession(sessionId, userId));
    }
}
