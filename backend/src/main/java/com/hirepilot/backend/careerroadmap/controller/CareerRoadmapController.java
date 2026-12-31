package com.hirepilot.backend.careerroadmap.controller;

import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.MilestoneUpdate;
import com.hirepilot.backend.careerroadmap.service.CareerRoadmapService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/roadmap")
public class CareerRoadmapController {

    private final CareerRoadmapService careerRoadmapService;

    public CareerRoadmapController(
            CareerRoadmapService careerRoadmapService
    ) {
        this.careerRoadmapService = careerRoadmapService;
    }

    @GetMapping
    public CareerRoadmapResponse getRoadmap(HttpSession session) {
        return careerRoadmapService.getRoadmap(authenticatedUserId(session));
    }

    @PostMapping("/refresh")
    public CareerRoadmapResponse refreshRoadmap(HttpSession session) {
        return careerRoadmapService.refreshRoadmap(
                authenticatedUserId(session)
        );
    }

    @PutMapping("/milestones/{milestoneId}")
    public CareerRoadmapResponse setMilestoneCompleted(
            @PathVariable String milestoneId,
            @RequestBody MilestoneUpdate update,
            HttpSession session
    ) {
        if (update == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A milestone completion state is required."
            );
        }
        return careerRoadmapService.setMilestoneCompleted(
                authenticatedUserId(session),
                milestoneId,
                update.completed()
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
