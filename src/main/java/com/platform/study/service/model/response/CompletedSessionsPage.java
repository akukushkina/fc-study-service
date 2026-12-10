package com.platform.study.service.model.response;

import lombok.Builder;

import java.util.List;

@Builder
public record CompletedSessionsPage(
        List<CompletedSessionResponse> content,
        int page,
        int pageSize,
        boolean last) {
}