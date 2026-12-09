package com.platform.study.service.controller;

import com.platform.study.service.model.request.ReviewRequest;
import com.platform.study.service.model.request.SessionRequest;
import com.platform.study.service.model.response.ReviewResponse;
import com.platform.study.service.model.response.SessionResponse;
import com.platform.study.service.model.response.SessionStateResponse;
import com.platform.study.service.service.ReviewService;
import com.platform.study.service.service.StudyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.platform.study.service.util.ApplicationConstant.*;

@RestController
@Slf4j
@RequestMapping("/api/v1/sessions")
public class StudyServiceController extends BaseApiController {

    private final StudyService studyService;
    private final ReviewService reviewService;

    public StudyServiceController(StudyService studyService, ReviewService reviewService) {
        this.studyService = studyService;
        this.reviewService = reviewService;
    }

    @PostMapping
    public ResponseEntity<SessionResponse> startSession(@NotBlank(message = HEADER_VALIDATION) @RequestHeader(USER_ID) String userId,
                                                        @Valid @RequestBody SessionRequest sessionRequest) {
        log.info("Entering into startSession method");

        SessionResponse response = studyService.fetchDueCards(userId, sessionRequest);

        // Flow 1: 201 when a session is created, 200 with an empty list when no cards are due.
        HttpStatus status = response.getSessionId() != null ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionStateResponse> getSession(@NotBlank(message = HEADER_VALIDATION) @RequestHeader(USER_ID) String userId,
                                                           @PathVariable("sessionId") String sessionId) {
        log.info("Entering into getSession method");

        return ResponseEntity.ok(studyService.getSession(userId, sessionId));
    }

    @PostMapping("/{sessionId}/reviews")
    public ResponseEntity<ReviewResponse> submitReview(@NotBlank(message = HEADER_VALIDATION) @RequestHeader(USER_ID) String userId,
                                                       @Valid @RequestBody ReviewRequest reviewRequest,
                                                       @PathVariable("sessionId") String sessionId) {
        log.info("Entering into submitReview method");

        ReviewResponse reviewResponse = reviewService.reviewCard(userId, reviewRequest, sessionId);

        return ResponseEntity.status(HttpStatus.CREATED).body(reviewResponse);
    }

    @GetMapping("/{sessionId}/reviews")
    public ResponseEntity<List<ReviewResponse>> getReviews(@NotBlank(message = HEADER_VALIDATION) @RequestHeader(USER_ID) String userId,
                                                           @PathVariable("sessionId") String sessionId) {
        log.info("Entering into getReviews method");

        return ResponseEntity.ok(reviewService.getReviews(userId, sessionId));
    }
}
