package com.platform.study.service.kafka;

import com.platform.study.service.exception.InvalidEventException;
import com.platform.study.service.model.event.UserDeletedEvent;
import com.platform.study.service.service.UserDataCleanupService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Removes the data of a deleted account. Errors are retried, then the record goes to the dead-letter topic. */
@Component
@Slf4j
public class UserDeletedConsumer {

    private final EventParser eventParser;
    private final UserDataCleanupService cleanupService;

    public UserDeletedConsumer(EventParser eventParser, UserDataCleanupService cleanupService) {
        this.eventParser = eventParser;
        this.cleanupService = cleanupService;
    }

    @KafkaListener(topics = "${fc.kafka.topics.user-deleted}")
    public void onMessage(String payload) {
        UserDeletedEvent event = eventParser.parse(payload, UserDeletedEvent.class);
        if (event.userId() == null || event.userId().isBlank()) {
            throw new InvalidEventException("A user.deleted event needs a userId");
        }
        log.info("Received {} {}", UserDeletedEvent.TYPE, event.eventId());
        cleanupService.deleteUserData(event.userId());
    }
}