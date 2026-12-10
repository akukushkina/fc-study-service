package com.platform.study.service.service.impl;

import com.platform.study.service.entity.ReviewsEntity;
import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.CardAlreadyReviewedException;
import com.platform.study.service.exception.CardDoesnotBelongToSessionException;
import com.platform.study.service.exception.SessionIsNotActiveException;
import com.platform.study.service.mapper.StudyMapper;
import com.platform.study.service.model.event.CardReviewedEvent;
import com.platform.study.service.model.event.SessionCompletedEvent;
import com.platform.study.service.model.event.CardReviewedEvent;
import com.platform.study.service.model.event.SessionCompletedEvent;
import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.sm2.Sm2Result;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.repository.ReviewRepository;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.DeckServiceClientService;
import com.platform.study.service.service.EventPublisherService;
import com.platform.study.service.service.ReviewService;
import com.platform.study.service.service.SessionAccessGuard;
import com.platform.study.service.service.Sm2Service;
import com.platform.study.service.util.TraceIds;
import com.platform.study.service.metrics.StudyMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.platform.study.service.util.ApplicationConstant.DEFAULT_EASE_FACTOR;
import static com.platform.study.service.util.ApplicationConstant.DEFAULT_INTERVAL;
import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
import static com.platform.study.service.util.ApplicationConstant.SESSION_COMPLETED;


@Service
@Slf4j
public class ReviewServiceImpl implements ReviewService {
    private final SessionRepository sessionRepository;
    private final ReviewRepository reviewRepository;
    private final Sm2Service sm2Service;
    private final DeckServiceClientService deckServiceClientService;
    private final StudyMapper studyMapper;
    private final SessionAccessGuard sessionAccessGuard;
    private final EventPublisherService eventPublisher;
    private final StudyMetrics metrics;

    public ReviewServiceImpl(SessionRepository sessionRepository,
                             ReviewRepository reviewRepository,
                             Sm2Service sm2Service,
                             DeckServiceClientService deckServiceClientService,
                             StudyMapper studyMapper,
                             SessionAccessGuard sessionAccessGuard,
                             EventPublisherService eventPublisher,
                             StudyMetrics metrics) {
        this.metrics = metrics;
        this.sessionRepository = sessionRepository;
        this.reviewRepository = reviewRepository;
        this.sm2Service = sm2Service;
        this.deckServiceClientService = deckServiceClientService;
        this.studyMapper = studyMapper;
        this.sessionAccessGuard = sessionAccessGuard;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public ReviewResponse reviewCard(String userId, ReviewRequest reviewRequest, String sessionId) {
        SessionEntity sessionEntity = sessionAccessGuard.getOwnedSession(sessionId, userId);

        if (!SESSION_ACTIVE.equals(sessionEntity.getStatus())) {
            throw new SessionIsNotActiveException("This session is not active anymore: " + sessionId);
        }

        if (!sessionEntity.getCardIds().contains(reviewRequest.getCardId())) {
            throw new CardDoesnotBelongToSessionException("The card does not belong to this session");
        }

        if (reviewRepository.existsBySessionIdAndCardId(sessionId, reviewRequest.getCardId())) {
            throw new CardAlreadyReviewedException("The card has been already reviewed");
        }

        CardResponse cardResponse = deckServiceClientService.getCard(reviewRequest.getCardId());
        log.info("Card to review is: {}", cardResponse);

        // A card that has never been reviewed may come back without SM-2 values.
        float currentEaseFactor = cardResponse.easeFactor() != null ? cardResponse.easeFactor() : DEFAULT_EASE_FACTOR;
        int currentInterval = cardResponse.interval() != null ? cardResponse.interval() : DEFAULT_INTERVAL;

        Sm2Result sm2Result = sm2Service.getSm2Result(currentEaseFactor, currentInterval, reviewRequest.getQualityRating());

        Sm2UpdateRequest sm2UpdateRequest = Sm2UpdateRequest.builder()
                .interval(sm2Result.interval())
                .easeFactor(sm2Result.easeFactor())
                .nextReviewDate(sm2Result.nextReviewDate())
                .build();

        // Update the card before saving the review: if this fails, nothing is saved and the user can retry.
        deckServiceClientService.updateSm2(sm2UpdateRequest, reviewRequest.getCardId());

        ReviewsEntity entity = ReviewsEntity.builder()
                .reviewId(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .cardId(reviewRequest.getCardId())
                .userId(userId)
                .previousEaseFactor(currentEaseFactor)
                .previousInterval(currentInterval)
                .nextReviewDate(sm2Result.nextReviewDate())
                .qualityRating(reviewRequest.getQualityRating())
                .newInterval(sm2Result.interval())
                .newEaseFactor(sm2Result.easeFactor())
                .reviewedAt(Instant.now())
                .build();

        reviewRepository.save(entity);
        metrics.reviewed(entity.getQualityRating());

        eventPublisher.publishCardReviewed(CardReviewedEvent.builder()
                .eventType(CardReviewedEvent.TYPE)
                .eventId(UUID.randomUUID().toString())
                .traceId(TraceIds.current())
                .userId(userId)
                .sessionId(sessionId)
                .deckId(sessionEntity.getDeckId())
                .cardId(entity.getCardId())
                .qualityRating(entity.getQualityRating())
                .newInterval(entity.getNewInterval())
                .newEaseFactor(entity.getNewEaseFactor())
                .reviewedAt(entity.getReviewedAt())
                .build());

        String sessionStatus = completeSessionIfAllCardsReviewed(sessionEntity);

        ReviewResponse response = studyMapper.mapToReviewResponse(entity);
        response.setSessionStatus(sessionStatus);
        log.info("Review response is: {}", response);

        return response;
    }

    @Override
    public List<ReviewResponse> getReviews(String userId, String sessionId) {
        sessionAccessGuard.getOwnedSession(sessionId, userId);

        return studyMapper.mapToReviewResponses(
                reviewRepository.findAllBySessionIdOrderByReviewedAtAsc(sessionId));
    }

    private String completeSessionIfAllCardsReviewed(SessionEntity sessionEntity) {
        List<ReviewsEntity> reviews = reviewRepository.findAllBySessionId(sessionEntity.getSessionId());

        if (reviews.size() < sessionEntity.getTotalCards()) {
            return sessionEntity.getStatus();
        }

        double average = reviews.stream()
                .mapToInt(ReviewsEntity::getQualityRating)
                .average()
                .orElse(0);

        sessionEntity.setStatus(SESSION_COMPLETED);
        sessionEntity.setCompletedAt(Instant.now());
        sessionEntity.setAvgQualityRating((float) average);
        sessionRepository.save(sessionEntity);
        metrics.sessionCompleted(reviews.size());

        eventPublisher.publishSessionCompleted(SessionCompletedEvent.builder()
                .eventType(SessionCompletedEvent.TYPE)
                .eventId(UUID.randomUUID().toString())
                .traceId(TraceIds.current())
                .userId(sessionEntity.getUserId())
                .sessionId(sessionEntity.getSessionId())
                .deckId(sessionEntity.getDeckId())
                .durationSeconds(sessionEntity.getStartedAt() != null
                        ? Duration.between(sessionEntity.getStartedAt(), sessionEntity.getCompletedAt()).getSeconds() : 0)
                .totalCardsReviewed(reviews.size())
                .avgQualityRating(sessionEntity.getAvgQualityRating())
                .completedAt(sessionEntity.getCompletedAt())
                .build());

        log.info("Session {} completed, {} cards reviewed, average quality {}",
                sessionEntity.getSessionId(), reviews.size(), average);

        return SESSION_COMPLETED;
    }
}
