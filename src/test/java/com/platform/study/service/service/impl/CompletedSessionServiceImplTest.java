package com.platform.study.service.service.impl;

import com.platform.study.service.entity.SessionEntity;
import com.platform.study.service.exception.ValidationException;
import com.platform.study.service.model.response.CompletedSessionsPage;
import com.platform.study.service.repository.SessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompletedSessionServiceImplTest {

    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-08T00:00:00Z");

    @Mock
    private SessionRepository sessionRepository;

    @Test
    void returnsCompletedSessionsInTheRangeAsOnePage() {
        SessionEntity session = SessionEntity.builder().sessionId("s1").userId("u1").deckId("d1")
                .status("COMPLETED").completedAt(Instant.parse("2026-12-03T10:00:00Z")).totalCards(5).avgQualityRating(3.5f).build();
        when(sessionRepository.findByStatusCompletedBetween(eq("COMPLETED"), eq(FROM), eq(TO), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(session), PageRequest.of(0, 500), 1));

        CompletedSessionsPage page = new CompletedSessionServiceImpl(sessionRepository).findCompleted(FROM, TO, 0, 500);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).sessionId()).isEqualTo("s1");
        assertThat(page.content().get(0).userId()).isEqualTo("u1");
        assertThat(page.content().get(0).deckId()).isEqualTo("d1");
        assertThat(page.content().get(0).totalCards()).isEqualTo(5);
        assertThat(page.content().get(0).avgQualityRating()).isEqualTo(3.5f);
        assertThat(page.last()).isTrue();
    }

    @Test
    void pagesAreSortedByCompletionTimeThenId() {
        when(sessionRepository.findByStatusCompletedBetween(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 10), 0));

        new CompletedSessionServiceImpl(sessionRepository).findCompleted(FROM, TO, 2, 10);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(sessionRepository).findByStatusCompletedBetween(any(), any(), any(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().stream().map(order -> order.getProperty()).toList())
                .containsExactly("completedAt", "sessionId");
    }

    @Test
    void rejectsAnEmptyOrReversedRange() {
        CompletedSessionServiceImpl service = new CompletedSessionServiceImpl(sessionRepository);

        assertThatThrownBy(() -> service.findCompleted(TO, FROM, 0, 10)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.findCompleted(FROM, FROM, 0, 10)).isInstanceOf(ValidationException.class);
        verifyNoInteractions(sessionRepository);
    }
}