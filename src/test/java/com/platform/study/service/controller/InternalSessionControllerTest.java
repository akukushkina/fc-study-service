package com.platform.study.service.controller;

import com.platform.study.service.model.response.CompletedSessionResponse;
import com.platform.study.service.model.response.CompletedSessionsPage;
import com.platform.study.service.service.CompletedSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalSessionController.class)
class InternalSessionControllerTest {

    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-08T00:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CompletedSessionService completedSessionService;

    @Test
    void returnsCompletedSessions() throws Exception {
        when(completedSessionService.findCompleted(FROM, TO, 1, 50)).thenReturn(CompletedSessionsPage.builder()
                .content(List.of(CompletedSessionResponse.builder().sessionId("s1").userId("u1").deckId("d1")
                        .completedAt(Instant.parse("2026-12-03T10:00:00Z")).totalCards(4).avgQualityRating(4f).build()))
                .page(1).pageSize(50).last(true).build());

        mockMvc.perform(get("/internal/sessions/completed")
                        .param("from", "2026-12-01T00:00:00Z").param("to", "2026-12-08T00:00:00Z")
                        .param("page", "1").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sessionId").value("s1"))
                .andExpect(jsonPath("$.content[0].completedAt").value("2026-12-03T10:00:00Z"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void usesDefaultsForBadPagingParameters() throws Exception {
        when(completedSessionService.findCompleted(FROM, TO, 0, 500)).thenReturn(CompletedSessionsPage.builder()
                .content(List.of()).page(0).pageSize(500).last(true).build());

        mockMvc.perform(get("/internal/sessions/completed")
                        .param("from", "2026-12-01T00:00:00Z").param("to", "2026-12-08T00:00:00Z")
                        .param("page", "-1").param("size", "100000"))
                .andExpect(status().isOk());
    }

    @Test
    void missingOrInvalidDatesAreBadRequests() throws Exception {
        mockMvc.perform(get("/internal/sessions/completed").param("from", "2026-12-01T00:00:00Z"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/internal/sessions/completed").param("from", "yesterday").param("to", "today"))
                .andExpect(status().isBadRequest());
    }
}