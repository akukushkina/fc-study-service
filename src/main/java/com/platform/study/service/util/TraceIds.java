package com.platform.study.service.util;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;

/**
 * The trace id of the current request, for event payloads. Filled in when the OpenTelemetry Java agent is
 * running (see the Dockerfile); null otherwise.
 */
public final class TraceIds {

    private TraceIds() {
    }

    public static String current() {
        SpanContext context = Span.current().getSpanContext();
        return context.isValid() ? context.getTraceId() : null;
    }
}