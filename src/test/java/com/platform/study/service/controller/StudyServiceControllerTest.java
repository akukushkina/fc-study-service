package com.platform.study.service.controller;

import com.platform.study.service.exception.CardAlreadyReviewedException;
import com.platform.study.service.exception.ForbiddenException;
import com.platform.study.service.exception.ResourceNotFoundException;
import com.platform.study.service.exception.ServiceUnavailableException;
import com.platform.study.service.exception.SessionIsNotActiveException;
import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.model.response.SessionStateResponse;
import com.platform.study.service.service.ReviewService;
import com.platform.study.service.service.StudyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static com.platform.study.service.util.ApplicationConstant.SESSION_ACTIVE;
import static com.platform.study.service.util.ApplicationConstant.SESSION_COMPLETED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudyServiceController.class)
class StudyServiceControllerTest {

    private static final String SESSIONS_URL = "/api/v1/sessions";
    private static final String REVIEWS_URL = "/api/v1/sessions/session-1/reviews";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StudyService studyService;
    @MockBean
    private ReviewService reviewService;

    // ---------- start session ----------

    @Test
    void startSessionReturnsCreatedWithSessionIdAndCards() throws Exception {
        when(studyService.fetchDueCards(eq("user-1"), any(SessionRequest.class)))
                .thenReturn(SessionResponse.builder().sessionId("session-1").dueCards(List.of()).build());

        startSession("{\"deckId\":\"deck-1\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").value("session-1"));
    }

    @Test
    void startSessionReturnsOkWithMessageWhenNoCardsAreDue() throws Exception {
        when(studyService.fetchDueCards(eq("user-1"), any(SessionRequest.class)))
                .thenReturn(SessionResponse.builder().dueCards(List.of()).message("No cards due for deck: deck-1").build());

        startSession("{\"deckId\":\"deck-1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").doesNotExist())
                .andExpect(jsonPath("$.dueCards").isEmpty())
                .andExpect(jsonPath("$.message").value("No cards due for deck: deck-1"));
    }

    @Test
    void startSessionRejectsMissingDeckId() throws Exception {
        startSession("{}").andExpect(status().isBadRequest());
        verifyNoInteractions(studyService);
    }

    @Test
    void startSessionRejectsMalformedJson() throws Exception {
        startSession("{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or is not valid JSON"));
        verifyNoInteractions(studyService);
    }

    @Test
    void startSessionRejectsMissingUserHeader() throws Exception {
        mockMvc.perform(post(SESSIONS_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deckId\":\"deck-1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required header: X-User-Id"));
        verifyNoInteractions(studyService);
    }

    @Test
    void deckServiceDownReturnsServiceUnavailable() throws Exception {
        when(studyService.fetchDueCards(any(), any()))
                .thenThrow(new ServiceUnavailableException("deck-card-service is unavailable"));

        startSession("{\"deckId\":\"deck-1\"}").andExpect(status().isServiceUnavailable());
    }

    // ---------- get session ----------

    @Test
    void getSessionReturnsState() throws Exception {
        when(studyService.getSession("user-1", "session-1")).thenReturn(SessionStateResponse.builder()
                .sessionId("session-1").deckId("deck-1").status(SESSION_COMPLETED)
                .startedAt(Instant.parse("2026-12-01T10:00:00Z")).totalCards(2).avgQualityRating(3.5f).build());

        mockMvc.perform(get("/api/v1/sessions/session-1").header("X-User-Id", "user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(SESSION_COMPLETED))
                .andExpect(jsonPath("$.startedAt").value("2026-12-01T10:00:00Z"))
                .andExpect(jsonPath("$.totalCards").value(2))
                .andExpect(jsonPath("$.avgQualityRating").value(3.5));
    }

    @Test
    void getSessionReturnsNotFoundWithMessage() throws Exception {
        when(studyService.getSession(any(), any()))
                .thenThrow(new ResourceNotFoundException("No session found for sessionId: session-1"));

        mockMvc.perform(get("/api/v1/sessions/session-1").header("X-User-Id", "user-1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No session found for sessionId: session-1"));
    }

    // ---------- submit review ----------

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

        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":4}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewId").value("review-1"))
                .andExpect(jsonPath("$.newInterval").value(15))
                .andExpect(jsonPath("$.nextReviewDate").value("2026-12-20"))
                .andExpect(jsonPath("$.sessionStatus").value(SESSION_ACTIVE));
    }

    @Test
    void submitReviewRejectsRatingAboveFive() throws Exception {
        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":9}").andExpect(status().isBadRequest());
        verifyNoInteractions(reviewService);
    }

    @Test
    void submitReviewRejectsNegativeRating() throws Exception {
        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":-1}").andExpect(status().isBadRequest());
        verifyNoInteractions(reviewService);
    }

    @Test
    void submitReviewRejectsMissingRating() throws Exception {
        submitReview("{\"cardId\":\"card-1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("qualityRating is required"));
        verifyNoInteractions(reviewService);
    }

    @Test
    void submitReviewRejectsMissingCardId() throws Exception {
        submitReview("{\"qualityRating\":4}").andExpect(status().isBadRequest());
        verifyNoInteractions(reviewService);
    }

    @Test
    void otherUsersSessionReturnsForbidden() throws Exception {
        when(reviewService.reviewCard(any(), any(), any())).thenThrow(new ForbiddenException("not yours"));

        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":4}").andExpect(status().isForbidden());
    }

    @Test
    void inactiveSessionReturnsConflict() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new SessionIsNotActiveException("not active"));

        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":4}").andExpect(status().isConflict());
    }

    @Test
    void duplicateReviewReturnsConflict() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new CardAlreadyReviewedException("already reviewed"));

        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":4}").andExpect(status().isConflict());
    }

    @Test
    void concurrentDuplicateCaughtByIndexReturnsConflict() throws Exception {
        when(reviewService.reviewCard(any(), any(), any()))
                .thenThrow(new DuplicateKeyException("E11000 duplicate key"));

        submitReview("{\"cardId\":\"card-1\",\"qualityRating\":4}").andExpect(status().isConflict());
    }

    // ---------- list reviews ----------

    @Test
    void getReviewsReturnsList() throws Exception {
        when(reviewService.getReviews("user-1", "session-1")).thenReturn(List.of(
                ReviewResponse.builder().reviewId("r1").cardId("card-1").qualityRating(4).build(),
                ReviewResponse.builder().reviewId("r2").cardId("card-2").qualityRating(2).build()));

        mockMvc.perform(get(REVIEWS_URL).header("X-User-Id", "user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].reviewId").value("r1"))
                .andExpect(jsonPath("$[1].qualityRating").value(2));
    }

    // ---------- other ----------

    @Test
    void unknownUrlReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/nothing-here").header("X-User-Id", "user-1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongMethodReturnsMethodNotAllowed() throws Exception {
        mockMvc.perform(get(SESSIONS_URL).header("X-User-Id", "user-1"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void corsPreflightAllowsFrontendOrigin() throws Exception {
        mockMvc.perform(options(SESSIONS_URL)
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type,X-User-Id"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void corsPreflightRejectsUnknownOrigin() throws Exception {
        mockMvc.perform(options(SESSIONS_URL)
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private ResultActions startSession(String body) throws Exception {
        return mockMvc.perform(post(SESSIONS_URL)
                .header("X-User-Id", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions submitReview(String body) throws Exception {
        return mockMvc.perform(post(REVIEWS_URL)
                .header("X-User-Id", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
