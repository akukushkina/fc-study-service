package com.platform.study.service.service.impl;

import com.platform.study.service.entity.ReviewsEntity;
import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.CardAlreadyReviewedException;
import com.platform.study.service.exception.CardDoesnotBelongToSessionException;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.exception.ServiceUnavailableException;
import com.platform.study.service.exception.SessionIsNotActiveException;
import com.platform.study.service.mapper.StudyMapperImpl;
import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.response.CardResponse;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.sm2.Sm2Result;
import com.platform.study.service.model.sm2.Sm2UpdateRequest;
import com.platform.study.service.repository.ReviewRepository;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.model.event.CardReviewedEvent;
import com.platform.study.service.model.event.SessionCompletedEvent;
import com.platform.study.service.service.DeckServiceClientService;
import com.platform.study.service.service.EventPublisherService;
import com.platform.study.service.service.SessionAccessGuard;
import com.platform.study.service.service.Sm2Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
import static com.platform.study.service.util.ApplicationConstant.SESSION_COMPLETED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    private final io.micrometer.core.instrument.simple.SimpleMeterRegistry meters = new io.micrometer.core.instrument.simple.SimpleMeterRegistry();

    private static final String USER_ID = "user-1";
    private static final String SESSION_ID = "session-1";
    private static final String CARD_ID = "card-1";
    private static final String OTHER_CARD_ID = "card-2";

    @Mock
    private SessionRepository sessionRepository;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private Sm2Service sm2Service;
    @Mock
    private DeckServiceClientService deckServiceClient;
    @Mock
    private EventPublisherService eventPublisher;

    private ReviewServiceImpl reviewService;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewServiceImpl(sessionRepository, reviewRepository, sm2Service,
                deckServiceClient, new StudyMapperImpl(), new SessionAccessGuard(sessionRepository), eventPublisher,
                new com.platform.study.service.metrics.StudyMetrics(meters));
    }

    @Test
    void usesDefaultSm2ValuesWhenCardHasNeverBeenReviewed() {
        LocalDate nextReview = LocalDate.now().plusDays(1);
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));
        when(reviewRepository.existsBySessionIdAndCardId(SESSION_ID, CARD_ID)).thenReturn(false);
        when(deckServiceClient.getCard(CARD_ID)).thenReturn(CardResponse.builder().id(CARD_ID).build());
        when(sm2Service.getSm2Result(2.5f, 0, 4)).thenReturn(new Sm2Result(2.5f, 1, nextReview));
        when(reviewRepository.findAllBySessionId(SESSION_ID)).thenReturn(List.of(review(4)));

        reviewService.reviewCard(USER_ID, request(CARD_ID, 4), SESSION_ID);

        ArgumentCaptor<ReviewsEntity> saved = ArgumentCaptor.forClass(ReviewsEntity.class);
        verify(reviewRepository).save(saved.capture());
        assertThat(saved.getValue().getPreviousEaseFactor()).isEqualTo(2.5f);
        assertThat(saved.getValue().getPreviousInterval()).isZero();
    }

    @Test
    void getReviewsReturnsSessionReviewsInOrder() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));
        ReviewsEntity first = ReviewsEntity.builder().reviewId("r1").cardId(CARD_ID).qualityRating(4).build();
        ReviewsEntity second = ReviewsEntity.builder().reviewId("r2").cardId(OTHER_CARD_ID).qualityRating(2).build();
        when(reviewRepository.findAllBySessionIdOrderByReviewedAtAsc(SESSION_ID)).thenReturn(List.of(first, second));

        List<ReviewResponse> reviews = reviewService.getReviews(USER_ID, SESSION_ID);

        assertThat(reviews).extracting(ReviewResponse::getReviewId).containsExactly("r1", "r2");
        assertThat(reviews).extracting(ReviewResponse::getQualityRating).containsExactly(4, 2);
    }

    @Test
    void getReviewsRejectsOtherUser() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));

        assertThatThrownBy(() -> reviewService.getReviews("someone-else", SESSION_ID))
                .isInstanceOf(ForbiddenException.class);
        verify(reviewRepository, never()).findAllBySessionIdOrderByReviewedAtAsc(any());
    }

    @Test
    void throwsNotFoundWhenSessionDoesNotExist() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.reviewCard(USER_ID, request(CARD_ID, 4), SESSION_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(SESSION_ID);
        verifyNoInteractions(deckServiceClient);
    }

    @Test
    void throwsForbiddenWhenSessionBelongsToAnotherUser() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));

        assertThatThrownBy(() -> reviewService.reviewCard("someone-else", request(CARD_ID, 4), SESSION_ID))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(deckServiceClient);
    }

    @Test
    void throwsConflictWhenSessionIsNotActive() {
        SessionEntity session = activeSession(2);
        session.setStatus(SESSION_COMPLETED);
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> reviewService.reviewCard(USER_ID, request(CARD_ID, 4), SESSION_ID))
                .isInstanceOf(SessionIsNotActiveException.class);
        verifyNoInteractions(deckServiceClient);
    }

    @Test
    void throwsConflictWhenCardIsNotInSession() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));

        assertThatThrownBy(() -> reviewService.reviewCard(USER_ID, request("unknown-card", 4), SESSION_ID))
                .isInstanceOf(CardDoesnotBelongToSessionException.class);
        verifyNoInteractions(deckServiceClient);
    }

    @Test
    void throwsConflictWhenCardWasAlreadyReviewed() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(activeSession(2)));
        when(reviewRepository.existsBySessionIdAndCardId(SESSION_ID, CARD_ID)).thenReturn(true);

        assertThatThrownBy(() -> reviewService.reviewCard(USER_ID, request(CARD_ID, 4), SESSION_ID))
                .isInstanceOf(CardAlreadyReviewedException.class);
        verifyNoInteractions(deckServiceClient);
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void recordsReviewAndUpdatesCardWhenCardsRemain() {
        LocalDate nextReview = LocalDate.now().plusDays(15);
        stubCardAndCalculation(activeSession(2), new Sm2Result(2.36f, 15, nextReview), 3);
        when(reviewRepository.findAllBySessionId(SESSION_ID)).thenReturn(List.of(review(3)));

        ReviewResponse response = reviewService.reviewCard(USER_ID, request(CARD_ID, 3), SESSION_ID);

        ArgumentCaptor<Sm2UpdateRequest> update = ArgumentCaptor.forClass(Sm2UpdateRequest.class);
        ArgumentCaptor<ReviewsEntity> saved = ArgumentCaptor.forClass(ReviewsEntity.class);
        InOrder order = inOrder(deckServiceClient, reviewRepository);
        order.verify(deckServiceClient).updateSm2(update.capture(), eq(CARD_ID));
        order.verify(reviewRepository).save(saved.capture());

        assertThat(update.getValue().interval()).isEqualTo(15);
        assertThat(update.getValue().easeFactor()).isEqualTo(2.36f);
        assertThat(update.getValue().nextReviewDate()).isEqualTo(nextReview);

        ReviewsEntity review = saved.getValue();
        assertThat(review.getReviewId()).isNotBlank();
        assertThat(review.getSessionId()).isEqualTo(SESSION_ID);
        assertThat(review.getCardId()).isEqualTo(CARD_ID);
        assertThat(review.getUserId()).isEqualTo(USER_ID);
        assertThat(review.getQualityRating()).isEqualTo(3);
        assertThat(review.getPreviousInterval()).isEqualTo(6);
        assertThat(review.getPreviousEaseFactor()).isEqualTo(2.5f);
        assertThat(review.getNewInterval()).isEqualTo(15);
        assertThat(review.getNewEaseFactor()).isEqualTo(2.36f);
        assertThat(review.getNextReviewDate()).isEqualTo(nextReview);
        assertThat(review.getReviewedAt()).isNotNull();

        verify(sessionRepository, never()).save(any());
        verify(eventPublisher, never()).publishSessionCompleted(any());
        ArgumentCaptor<CardReviewedEvent> reviewed = ArgumentCaptor.forClass(CardReviewedEvent.class);
        verify(eventPublisher).publishCardReviewed(reviewed.capture());
        assertThat(reviewed.getValue().userId()).isEqualTo(USER_ID);
        assertThat(reviewed.getValue().sessionId()).isEqualTo(SESSION_ID);
        assertThat(reviewed.getValue().deckId()).isEqualTo("deck-1");
        assertThat(reviewed.getValue().cardId()).isEqualTo(CARD_ID);
        assertThat(reviewed.getValue().qualityRating()).isEqualTo(3);
        assertThat(response.getReviewId()).isEqualTo(review.getReviewId());
        assertThat(response.getCardId()).isEqualTo(CARD_ID);
        assertThat(response.getNewInterval()).isEqualTo(15);
        assertThat(response.getNextReviewDate()).isEqualTo(nextReview);
        assertThat(response.getSessionStatus()).isEqualTo(SESSION_ACTIVE);
    }

    @Test
    void completesSessionWhenLastCardIsReviewed() {
        SessionEntity session = activeSession(2);
        stubCardAndCalculation(session, new Sm2Result(2.6f, 15, LocalDate.now().plusDays(15)), 5);
        when(reviewRepository.findAllBySessionId(SESSION_ID)).thenReturn(List.of(review(2), review(5)));

        ReviewResponse response = reviewService.reviewCard(USER_ID, request(CARD_ID, 5), SESSION_ID);

        ArgumentCaptor<SessionEntity> savedSession = ArgumentCaptor.forClass(SessionEntity.class);
        verify(sessionRepository).save(savedSession.capture());
        assertThat(savedSession.getValue().getStatus()).isEqualTo(SESSION_COMPLETED);
        assertThat(savedSession.getValue().getCompletedAt()).isNotNull();
        assertThat(savedSession.getValue().getAvgQualityRating()).isEqualTo(3.5f);
        assertThat(response.getSessionStatus()).isEqualTo(SESSION_COMPLETED);
        assertThat(meters.get("study.sessions.completed").counter().count()).isEqualTo(1.0);
        assertThat(meters.get("study.reviews").tag("quality", "5").counter().count()).isEqualTo(1.0);
        assertThat(meters.get("study.session.cards").summary().totalAmount()).isEqualTo(2.0);

        ArgumentCaptor<SessionCompletedEvent> completed = ArgumentCaptor.forClass(SessionCompletedEvent.class);
        verify(eventPublisher).publishSessionCompleted(completed.capture());
        assertThat(completed.getValue().sessionId()).isEqualTo(SESSION_ID);
        assertThat(completed.getValue().userId()).isEqualTo(USER_ID);
        assertThat(completed.getValue().totalCardsReviewed()).isEqualTo(2);
        assertThat(completed.getValue().avgQualityRating()).isEqualTo(3.5f);
        verify(eventPublisher).publishCardReviewed(any());
    }

    @Test
    void doesNotSaveReviewWhenCardUpdateFails() {
        stubCardAndCalculation(activeSession(2), new Sm2Result(2.6f, 15, LocalDate.now().plusDays(15)), 5);
        when(deckServiceClient.updateSm2(any(), eq(CARD_ID)))
                .thenThrow(new ServiceUnavailableException("deck-card-service is down"));

        assertThatThrownBy(() -> reviewService.reviewCard(USER_ID, request(CARD_ID, 5), SESSION_ID))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(reviewRepository, never()).save(any());
        verify(sessionRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    private void stubCardAndCalculation(SessionEntity session, Sm2Result result, int quality) {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));
        when(reviewRepository.existsBySessionIdAndCardId(SESSION_ID, CARD_ID)).thenReturn(false);
        when(deckServiceClient.getCard(CARD_ID)).thenReturn(card());
        when(sm2Service.getSm2Result(2.5f, 6, quality)).thenReturn(result);
    }

    private static SessionEntity activeSession(int totalCards) {
        return SessionEntity.builder()
                .sessionId(SESSION_ID)
                .userId(USER_ID)
                .deckId("deck-1")
                .cardIds(List.of(CARD_ID, OTHER_CARD_ID))
                .status(SESSION_ACTIVE)
                .totalCards(totalCards)
                .build();
    }

    private static CardResponse card() {
        return CardResponse.builder()
                .id(CARD_ID)
                .easeFactor(2.5f)
                .interval(6)
                .build();
    }

    private static ReviewRequest request(String cardId, int quality) {
        return ReviewRequest.builder().cardId(cardId).qualityRating(quality).build();
    }

    private static ReviewsEntity review(int quality) {
        return ReviewsEntity.builder().sessionId(SESSION_ID).qualityRating(quality).build();
    }
}
