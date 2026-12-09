package com.platform.study.service.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionResponse {
    /** Null when no cards are due, because no session is created then. */
    private String sessionId;
    private List<DueCard> dueCards;
    /** Set only when no cards are due. */
    private String message;
}
