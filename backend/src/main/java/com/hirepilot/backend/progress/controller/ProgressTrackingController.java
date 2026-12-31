package com.hirepilot.backend.progress.controller;

import com.hirepilot.backend.progress.dto.ProgressTrackingResponse;
import com.hirepilot.backend.progress.service.ProgressTrackingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/progress")
public class ProgressTrackingController {

    private final ProgressTrackingService progressTrackingService;

    public ProgressTrackingController(
            ProgressTrackingService progressTrackingService
    ) {
        this.progressTrackingService = progressTrackingService;
    }

    @GetMapping
    public ProgressTrackingResponse getProgress(HttpSession session) {
        Object value = session.getAttribute("authenticatedUserId");
        if (!(value instanceof Long userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to view your progress."
            );
        }
        return progressTrackingService.getProgress(userId);
    }
}
