package com.platform.study.service.service;

import com.platform.study.service.model.event.CardReviewedEvent;
import com.platform.study.service.model.event.SessionCompletedEvent;

/**
 * Publishes study events. Publishing is best effort: a broker failure is logged and counted,
 * and never fails the review request.
 */
public interface EventPublisherService {

    void publishCardReviewed(CardReviewedEvent event);

    void publishSessionCompleted(SessionCompletedEvent event);
}
