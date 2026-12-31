package com.hirepilot.backend.preparation.controller;

import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.dto.PreparationHubResponse.TopicCompletionRequest;
import com.hirepilot.backend.preparation.service.PreparationHubService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/preparation")
public class PreparationHubController {

    private final PreparationHubService preparationHubService;

    public PreparationHubController(
            PreparationHubService preparationHubService
    ) {
        this.preparationHubService = preparationHubService;
    }

    @GetMapping
    public PreparationHubResponse getHub(HttpSession session) {
        return preparationHubService.getHub(authenticatedUserId(session));
    }

    @PutMapping("/topics/completion")
    public PreparationHubResponse setTopicCompleted(
            @RequestBody TopicCompletionRequest request,
            HttpSession session
    ) {
        if (request == null
                || request.topicName() == null
                || request.topicName().isBlank()
                || request.topicName().length() > 255
                || request.completed() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A topic name and completion state are required."
            );
        }
        return preparationHubService.setTopicCompleted(
                authenticatedUserId(session),
                request.topicName(),
                request.completed()
        );
    }

    private Long authenticatedUserId(HttpSession session) {
        Object value = session.getAttribute("authenticatedUserId");
        if (!(value instanceof Long userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to continue."
            );
        }
        return userId;
    }
}
