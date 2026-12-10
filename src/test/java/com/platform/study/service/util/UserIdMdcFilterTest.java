package com.platform.study.service.util;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class UserIdMdcFilterTest {

    @Test
    void theCallerIsInTheLoggingContextDuringTheRequestOnly() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-User-Id", "alice");
        AtomicReference<String> seen = new AtomicReference<>();

        new UserIdMdcFilter().doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(MDC.get("userId")));

        assertThat(seen.get()).isEqualTo("alice");
        assertThat(MDC.get("userId")).isNull();
    }

    @Test
    void requestsWithoutACallerLeaveTheContextEmpty() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>("unset");

        new UserIdMdcFilter().doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), (req, res) -> seen.set(MDC.get("userId")));

        assertThat(seen.get()).isNull();
    }
}