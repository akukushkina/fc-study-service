package com.platform.study.service.kafka;

import com.platform.study.service.exception.InvalidEventException;
import com.platform.study.service.model.event.UserDeletedEvent;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventParserTest {

    private final EventParser parser = new EventParser(JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build());

    @Test
    void parsesAnEventAndIgnoresUnknownFields() {
        UserDeletedEvent event = parser.parse("""
                {"eventType":"user.deleted","eventId":"e1","userId":"alice","deletedAt":"2026-12-18T10:00:00Z","extra":1}""",
                UserDeletedEvent.class);

        assertThat(event.eventId()).isEqualTo("e1");
        assertThat(event.userId()).isEqualTo("alice");
        assertThat(event.deletedAt()).isEqualTo(Instant.parse("2026-12-18T10:00:00Z"));
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> parser.parse("this is not json", UserDeletedEvent.class)).isInstanceOf(InvalidEventException.class);
    }

    @Test
    void rejectsAnEmptyPayload() {
        assertThatThrownBy(() -> parser.parse("  ", UserDeletedEvent.class)).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> parser.parse(null, UserDeletedEvent.class)).isInstanceOf(InvalidEventException.class);
    }
}