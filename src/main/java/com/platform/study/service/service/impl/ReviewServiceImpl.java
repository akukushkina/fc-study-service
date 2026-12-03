package com.platform.study.service.service.impl;

import com.platform.study.service.entity.ReviewsEntity;
import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.*;
import com.platform.study.service.mapper.StudyMapper;
import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.sm2.Sm2Result;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.repository.ReviewRepository;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.DeckServiceClientService;
import com.platform.study.service.service.ReviewService;
import com.platform.study.service.service.Sm2Service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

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

    public ReviewServiceImpl(SessionRepository sessionRepository,
                             ReviewRepository reviewRepository,
                             Sm2Service sm2Service, DeckServiceClientService deckServiceClientService, StudyMapper studyMapper) {
        this.sessionRepository = sessionRepository;
        this.reviewRepository = reviewRepository;
        this.sm2Service = sm2Service;
        this.deckServiceClientService = deckServiceClientService;
        this.studyMapper = studyMapper;
    }

    @Override
    public ReviewResponse reviewCard(String userId, ReviewRequest reviewRequest, String sessionId) {
        SessionEntity sessionEntity = sessionRepository.findById(sessionId).orElseThrow(() ->
                new ResourceNotFoundException("No session found for sessionId: " + sessionId));

        if(!sessionEntity.getUserId().equals(userId)){
            throw new ForbiddenException("This session does not belong to this user: !" + userId);
        }

        if(!SESSION_ACTIVE.equals(sessionEntity.getStatus())){
            throw new SessionIsNotActiveException("This session is not active anymore: " + sessionId);
        }

        if(!sessionEntity.getCardIds().contains(reviewRequest.getCardId())){
            throw new CardDoesnotBelongToSessionException("The card does not belong to this session");
        }

        if(reviewRepository.existsBySessionIdAndCardId(sessionId, reviewRequest.getCardId())){
            throw new CardAlreadyReviewedException("The card has been already reviewed");
        }


//        call deck card service
        CardResponse cardResponse = deckServiceClientService.getCard(reviewRequest.getCardId());

        log.info("Card to review is: {}", cardResponse);

        Sm2Result sm2Result = sm2Service.getSm2Result(cardResponse.easeFactor(), cardResponse.interval(), reviewRequest.getQualityRating());

        Sm2UpdateRequest sm2UpdateRequest = Sm2UpdateRequest.builder()
                .interval(sm2Result.interval())
                .easeFactor(sm2Result.easeFactor())
                .nextReviewDate(sm2Result.nextReviewDate())
                .build();

        deckServiceClientService.updateSm2(sm2UpdateRequest, reviewRequest.getCardId());

        ReviewsEntity entity = ReviewsEntity.builder()
                .reviewId(UUID.randomUUID().toString())
                .sessionId(sessionId)
                .cardId(cardResponse.id())
                .userId(userId)
                .previousEaseFactor(cardResponse.easeFactor())
                .previousInterval(cardResponse.interval())
                .nextReviewDate(sm2Result.nextReviewDate())
                .qualityRating(reviewRequest.getQualityRating())
                .newInterval(sm2Result.interval())
                .newEaseFactor(sm2Result.easeFactor())
                .reviewedAt(Instant.now())
                .build();

        reviewRepository.save(entity);

        String sessionStatus = completeSessionIfAllCardsReviewed(sessionEntity);

        ReviewResponse response = studyMapper.mapToReviewResponse(entity);
        response.setSessionStatus(sessionStatus);
        log.info("Review response is: {}", response);

        return response;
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

        // TODO: publish study.session.completed and card.reviewed events to Kafka (ST-25)
        log.info("Session {} completed, {} cards reviewed, average quality {}",
                sessionEntity.getSessionId(), reviews.size(), average);

        return SESSION_COMPLETED;
    }
}
