package com.platform.study.service.controller;

import com.platform.study.service.exception.CardAlreadyReviewedException;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.exception.SessionIsNotActiveException;
import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.service.ReviewService;
import com.platform.study.service.service.StudyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudyServiceController.class)
class StudyServiceControllerTest {

    private static final String REVIEWS_URL = "/api/v1/sessions/session-1/reviews";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StudyService studyService;
    @MockBean
    private ReviewService reviewService;

    @Test
    void startSessionReturnsSessionIdAndCards() throws Exception {
        // Flow 1 says 201. ST-14 changes the controller; update this test then.
        when(studyService.fetchDueCards(eq("user-1"), any(SessionRequest.class)))
                .thenReturn(SessionResponse.builder().sessionId("session-1").dueCards(List.of()).build());

        mockMvc.perform(post("/api/v1/sessions")
                        .header("X-User-Id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deckId\":\"deck-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value("session-1"));
    }

    @Test
    void submitReviewReturnsCreatedWithResult() throws Exception {
        when(reviewService.reviewCard(eq("user-1"), any(ReviewRequest.class), eq("session-1")))
                .thenReturn(ReviewResponse.builder()
                        .reviewId("review-1")
                        .cardId("card-1")
                        .qualityRating(4)
                        .newInterval(15)
                        .newEaseFactor(2.5f)
                        .nextReviewDate(LocalDate.of(2026, 12, 20))
                        .sessionStatus(SESSION_ACTIVE)
                        .build());

        submitReview(4)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewId").value("review-1"))
                .andExpect(jsonPath("$.newInterval").value(15))
                .andExpect(jsonPath("$.nextReviewDate").value("2026-12-20"))
                .andExpect(jsonPath("$.sessionStatus").value(SESSION_ACTIVE));
    }

    @Test
    void submitReviewRejectsRatingAboveFive() throws Exception {
        submitReview(9).andExpect(status().isBadRequest());
        verifyNoInteractions(reviewService);
    }

    @Test
    void submitReviewRejectsNegativeRating() throws Exception {
        submitReview(-1).andExpect(status().isBadRequest());
        verifyNoInteractions(reviewService);
    }

    @Test
    void missingSessionReturnsNotFoundWithMessage() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new ResourceNotFoundException("No session found for sessionId: session-1"));

        submitReview(4)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No session found for sessionId: session-1"));
    }

    @Test
    void otherUsersSessionReturnsForbidden() throws Exception {
        when(reviewService.reviewCard(any(), any(), any())).thenThrow(new ForbiddenException("not yours"));

        submitReview(4).andExpect(status().isForbidden());
    }

    @Test
    void inactiveSessionReturnsConflict() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new SessionIsNotActiveException("not active"));

        submitReview(4).andExpect(status().isConflict());
    }

    @Test
    void duplicateReviewReturnsConflict() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new CardAlreadyReviewedException("already reviewed"));

        submitReview(4).andExpect(status().isConflict());
    }

    private ResultActions submitReview(int quality) throws Exception {
        return mockMvc.perform(post(REVIEWS_URL)
                .header("X-User-Id", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cardId\":\"card-1\",\"qualityRating\":" + quality + "}"));
    }
}
