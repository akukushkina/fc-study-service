package com.platform.study.service.service.impl;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.DeckOwnerResponse;
import com.platform.study.service.model.response.DueCard;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.repository.SessionRepository;
import com.platform.study.service.service.DeckServiceClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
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

    private static final String USER_ID = "user-1";
    private static final String DECK_ID = "deck-1";

    @Mock
    private DeckServiceClientService deckServiceClient;
    @Mock
    private SessionRepository sessionRepository;

    private StudyServiceImpl studyService;

    @BeforeEach
    void setUp() {
        studyService = new StudyServiceImpl(deckServiceClient, sessionRepository);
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
    void throwsNotFoundWhenNoCardsAreDue() {
        // Flow 1 says this should be 200 with an empty list. ST-14 changes it; update this test then.
        when(deckServiceClient.getDeckOwner(DECK_ID)).thenReturn(owner(USER_ID));
        when(deckServiceClient.getDueCards(DECK_ID, 50)).thenReturn(List.of());

        assertThatThrownBy(() -> studyService.fetchDueCards(USER_ID, request()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(DECK_ID);
        verifyNoInteractions(sessionRepository);
    }

    @Test
    void createsActiveSessionWithDueCards() {
        List<DueCard> dueCards = List.of(dueCard("card-1"), dueCard("card-2"));
        when(deckServiceClient.getDeckOwner(DECK_ID)).thenReturn(owner(USER_ID));
        when(deckServiceClient.getDueCards(DECK_ID, 50)).thenReturn(dueCards);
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
