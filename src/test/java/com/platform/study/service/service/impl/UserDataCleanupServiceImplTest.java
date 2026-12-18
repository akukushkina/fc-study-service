package com.platform.study.service.service.impl;

import com.platform.study.service.repository.ReviewRepository;
import com.platform.study.service.repository.SessionRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDataCleanupServiceImplTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private SessionRepository sessionRepository;

    private SimpleMeterRegistry meters;
    private UserDataCleanupServiceImpl service;

    @BeforeEach
    void setUp() {
        meters = new SimpleMeterRegistry();
        service = new UserDataCleanupServiceImpl(reviewRepository, sessionRepository, meters);
    }

    @Test
    @DisplayName("Deletes the user's data from every collection, in order, and counts it")
    void deletesEverythingOfTheUser() {
        // GIVEN
        when(reviewRepository.deleteByUserId("alice")).thenReturn(3L);
        when(sessionRepository.deleteByUserId("alice")).thenReturn(4L);

        // WHEN
        service.deleteUserData("alice");

        // THEN
        InOrder inOrder = inOrder(reviewRepository, sessionRepository);
        inOrder.verify(reviewRepository).deleteByUserId("alice");
        inOrder.verify(sessionRepository).deleteByUserId("alice");
        assertThat(meters.get("userdata.deleted").tag("collection", "reviews").counter().count()).isEqualTo(3.0);
        assertThat(meters.get("userdata.deleted").tag("collection", "sessions").counter().count()).isEqualTo(4.0);
    }

    @Test
    @DisplayName("A user without data is not an error, so a redelivered event does no harm")
    void aUserWithoutDataIsNotAnError() {
        // WHEN
        service.deleteUserData("nobody");

        // THEN
        assertThat(meters.get("userdata.deleted").tag("collection", "reviews").counter().count()).isZero();
        assertThat(meters.get("userdata.deleted").tag("collection", "sessions").counter().count()).isZero();
    }

    @Test
    @DisplayName("A failing delete is passed on, so the event is retried")
    void aFailingDeleteIsPassedOn() {
        // GIVEN
        when(reviewRepository.deleteByUserId("alice")).thenThrow(new IllegalStateException("db down"));

        // WHEN / THEN
        assertThatThrownBy(() -> service.deleteUserData("alice")).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(sessionRepository);
    }
}