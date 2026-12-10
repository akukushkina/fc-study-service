package com.platform.study.service.service.impl;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.mapper.StudyMapperImpl;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.model.response.SessionStateResponse;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.DeckServiceClientService;
import com.platform.study.service.service.SessionAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.platform.study.service.util.ApplicationConstant.MAX_CARDS_PER_SESSION;
import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
import static com.platform.study.service.util.ApplicationConstant.SESSION_COMPLETED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudyServiceImplTest {

    private final io.micrometer.core.instrument.simple.SimpleMeterRegistry meters = new io.micrometer.core.instrument.simple.SimpleMeterRegistry();

    private static final String USER_ID = "user-1";
    private static final String DECK_ID = "deck-1";
    private static final String SESSION_ID = "session-1";

    @Mock
    private DeckServiceClientService deckServiceClient;
    @Mock
    private SessionRepository sessionRepository;

    private StudyServiceImpl studyService;

    @BeforeEach
    void setUp() {
        studyService = new StudyServiceImpl(deckServiceClient, sessionRepository,
                new SessionAccessGuard(sessionRepository), new StudyMapperImpl(),
                new com.platform.study.service.metrics.StudyMetrics(meters));
    }

    @Test
    void throwsForbiddenWhenDeckBelongsToAnotherUser() {
        when(deckServiceClient.getDeckOwner(DECK_ID)).thenReturn(owner("someone-else"));

        assertThatThrownBy(() -> studyService.fetchDueCards(USER_ID, request()))
                .isInstanceOf(ForbiddenException.class);
        verify(deckServiceClient, never()).getDueCards(anyString(), anyInt());
        verifyNoInteractions(sessionRepository);
    }

    @Test
    void returnsEmptyListAndCreatesNoSessionWhenNoCardsAreDue() {
        when(deckServiceClient.getDeckOwner(DECK_ID)).thenReturn(owner(USER_ID));
        when(deckServiceClient.getDueCards(DECK_ID, MAX_CARDS_PER_SESSION)).thenReturn(List.of());

        SessionResponse response = studyService.fetchDueCards(USER_ID, request());

        assertThat(response.getSessionId()).isNull();
        assertThat(response.getDueCards()).isEmpty();
        assertThat(response.getMessage()).contains(DECK_ID);
        verifyNoInteractions(sessionRepository);
    }

    @Test
    void createsActiveSessionWithDueCards() {
        List<DueCard> dueCards = List.of(dueCard("card-1"), dueCard("card-2"));
        when(deckServiceClient.getDeckOwner(DECK_ID)).thenReturn(owner(USER_ID));
        when(deckServiceClient.getDueCards(DECK_ID, MAX_CARDS_PER_SESSION)).thenReturn(dueCards);
        when(sessionRepository.save(any(SessionEntity.class))).thenAnswer(call -> call.getArgument(0));

        SessionResponse response = studyService.fetchDueCards(USER_ID, request());

        ArgumentCaptor<SessionEntity> saved = ArgumentCaptor.forClass(SessionEntity.class);
        verify(sessionRepository).save(saved.capture());
        SessionEntity session = saved.getValue();
        assertThat(session.getSessionId()).isNotBlank();
        assertThat(session.getUserId()).isEqualTo(USER_ID);
        assertThat(session.getDeckId()).isEqualTo(DECK_ID);
        assertThat(session.getStatus()).isEqualTo(SESSION_ACTIVE);
        assertThat(session.getStartedAt()).isNotNull();
        assertThat(session.getCompletedAt()).isNull();
        assertThat(session.getCardIds()).containsExactly("card-1", "card-2");
        assertThat(session.getTotalCards()).isEqualTo(2);

        assertThat(response.getSessionId()).isEqualTo(session.getSessionId());
        assertThat(response.getDueCards()).isEqualTo(dueCards);
        assertThat(response.getMessage()).isNull();
    }

    @Test
    void getSessionReturnsSessionState() {
        Instant started = Instant.parse("2026-12-01T10:00:00Z");
        Instant completed = Instant.parse("2026-12-01T10:15:00Z");
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(SessionEntity.builder()
                .sessionId(SESSION_ID).userId(USER_ID).deckId(DECK_ID).status(SESSION_COMPLETED)
                .startedAt(started).completedAt(completed).totalCards(2).avgQualityRating(3.5f)
                .cardIds(List.of("card-1", "card-2")).build()));

        SessionStateResponse state = studyService.getSession(USER_ID, SESSION_ID);

        assertThat(state.getSessionId()).isEqualTo(SESSION_ID);
        assertThat(state.getDeckId()).isEqualTo(DECK_ID);
        assertThat(state.getStatus()).isEqualTo(SESSION_COMPLETED);
        assertThat(state.getStartedAt()).isEqualTo(started);
        assertThat(state.getCompletedAt()).isEqualTo(completed);
        assertThat(state.getTotalCards()).isEqualTo(2);
        assertThat(state.getAvgQualityRating()).isEqualTo(3.5f);
    }

    @Test
    void getSessionThrowsNotFoundForUnknownSession() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studyService.getSession(USER_ID, SESSION_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(SESSION_ID);
    }

    @Test
    void getSessionThrowsForbiddenForOtherUser() {
        when(sessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(SessionEntity.builder()
                .sessionId(SESSION_ID).userId(USER_ID).build()));

        assertThatThrownBy(() -> studyService.getSession("someone-else", SESSION_ID))
                .isInstanceOf(ForbiddenException.class);
    }

    private static SessionRequest request() {
        return SessionRequest.builder().deckId(DECK_ID).build();
    }

    private static DeckOwnerResponse owner(String userId) {
        return DeckOwnerResponse.builder().userId(userId).deckId(DECK_ID).build();
    }

    private static DueCard dueCard(String id) {
        return DueCard.builder().id(id).deckId(DECK_ID).easeFactor(2.5f).interval(0).build();
    }
}
