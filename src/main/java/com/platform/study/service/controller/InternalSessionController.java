package com.platform.study.service.controller;

import com.platform.study.service.model.response.CompletedSessionsPage;
import com.platform.study.service.service.CompletedSessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Service to service endpoints. The api-gateway does not route /internal. */
@RestController
@Slf4j
@RequestMapping("/internal/sessions")
public class InternalSessionController {

    private final CompletedSessionService completedSessionService;

    public InternalSessionController(CompletedSessionService completedSessionService) {
        this.completedSessionService = completedSessionService;
    }

    @GetMapping("/completed")
    public ResponseEntity<CompletedSessionsPage> completedSessions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "500") int size) {
        log.info("Entering into completedSessions method");
        if (page < 0) page = 0;
        if (size < 1 || size > 1000) size = 500;

        return ResponseEntity.ok(completedSessionService.findCompleted(from, to, page, size));
    }
}