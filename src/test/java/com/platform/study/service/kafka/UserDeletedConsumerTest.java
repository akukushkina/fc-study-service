package com.platform.study.service.kafka;

import com.platform.study.service.exception.InvalidEventException;
import com.platform.study.service.service.UserDataCleanupService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserDeletedConsumerTest {

    @Mock
    private UserDataCleanupService cleanup;

    private final EventParser parser = new EventParser(JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build());

    @Test
    @DisplayName("Deletes the data of the user named in the event")
    void deletesTheDataOfTheUser() {
        new UserDeletedConsumer(parser, cleanup).onMessage("""
                {"eventType":"user.deleted","eventId":"e1","traceId":null,"userId":"alice",
                 "deletedAt":"2026-12-18T10:00:00Z","somethingNew":true}""");

        verify(cleanup).deleteUserData("alice");
    }

    @Test
    @DisplayName("An event without a userId is rejected and deletes nothing")
    void anEventWithoutAUserIdIsRejected() {
        UserDeletedConsumer consumer = new UserDeletedConsumer(parser, cleanup);

        assertThatThrownBy(() -> consumer.onMessage("{\"eventId\":\"e1\"}")).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> consumer.onMessage("{\"userId\":\"  \"}")).isInstanceOf(InvalidEventException.class);
        verifyNoInteractions(cleanup);
    }

    @Test
    @DisplayName("An unreadable payload is rejected and deletes nothing")
    void anUnreadablePayloadIsRejected() {
        UserDeletedConsumer consumer = new UserDeletedConsumer(parser, cleanup);

        assertThatThrownBy(() -> consumer.onMessage("this is not json")).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> consumer.onMessage("")).isInstanceOf(InvalidEventException.class);
        assertThatThrownBy(() -> consumer.onMessage(null)).isInstanceOf(InvalidEventException.class);
        verifyNoInteractions(cleanup);
    }
}