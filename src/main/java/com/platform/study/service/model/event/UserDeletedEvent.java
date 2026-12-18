package com.platform.study.service.model.event;

import java.time.Instant;

/**
 * Published by user-service (topic user.deleted) when an account is deleted. This service then deletes the data it
 * holds for {@code userId}, the username, which is the owner id of everything a user created.
 */
public record UserDeletedEvent(
        String eventType,
        String eventId,
        String traceId,
        String userId,
        Instant deletedAt) {

    public static final String TYPE = "user.deleted";
}