package com.hirepilot.backend.skillgap.controller;

import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/skill-gap-analysis")
public class SkillGapAnalysisController {

    private final SkillGapAnalysisService skillGapAnalysisService;

    public SkillGapAnalysisController(
            SkillGapAnalysisService skillGapAnalysisService
    ) {
        this.skillGapAnalysisService = skillGapAnalysisService;
    }

    @GetMapping("/users/{userId}")
    public SkillGapAnalysisResponse getAnalysis(
            @PathVariable Long userId,
            HttpSession session
    ) {
        Object authenticatedUserId =
                session.getAttribute("authenticatedUserId");
        if (!(authenticatedUserId instanceof Long)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Please log in to continue."
            );
        }
        if (!userId.equals(authenticatedUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view this analysis."
            );
        }
        return skillGapAnalysisService.analyze(userId);
    }
}
