package com.platform.study.service.kafka;

import com.platform.study.service.exception.InvalidEventException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Turns a raw Kafka payload into an event. A bad payload is not retried: it goes straight to the DLT. */
@Component
public class EventParser {

    private final ObjectMapper objectMapper;

    public EventParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T parse(String payload, Class<T> type) {
        if (payload == null || payload.isBlank()) {
            throw new InvalidEventException("Empty " + type.getSimpleName() + " payload");
        }
        try {
            return objectMapper.readValue(payload, type);
        } catch (JacksonException ex) {
            throw new InvalidEventException("Cannot parse " + type.getSimpleName() + ": " + ex.getOriginalMessage(), ex);
        }
    }
}