package com.hirepilot.backend.careerroadmap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Milestone;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Phase;
import com.hirepilot.backend.careerroadmap.entity.CareerRoadmap;
import com.hirepilot.backend.careerroadmap.repository.CareerRoadmapRepository;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.repository.UserRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillEvidence;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CareerRoadmapServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final CareerRoadmapRepository roadmapRepository =
            mock(CareerRoadmapRepository.class);
    private final SkillGapAnalysisService skillGapAnalysisService =
            mock(SkillGapAnalysisService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CareerRoadmapService service = new CareerRoadmapService(
            userRepository,
            roadmapRepository,
            skillGapAnalysisService,
            objectMapper
    );

    @Test
    void createsFivePersonalizedPhasesFromSavedSkillGapEvidence() {
        stubUser("Backend Engineer");
        when(roadmapRepository.findByUserId(7L))
                .thenReturn(Optional.empty());
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(skillGapAnalysis());
        when(roadmapRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CareerRoadmapResponse result = service.getRoadmap(7L);

        assertEquals(5, result.phases().size());
        assertTrue(result.phases().get(0).topics()
                .contains("Java Collections"));
        assertTrue(result.phases().get(1).topics()
                .contains("Java service development"));
        assertEquals(2, result.completedEvaluationCount());
        assertTrue(result.resumeAnalysisAvailable());
        assertEquals(0, result.completionPercentage());
        assertTrue(result.totalMilestones() > 0);
        assertEquals("High", result.phases().get(0).priority());
        verify(roadmapRepository).save(any(CareerRoadmap.class));
    }

    @Test
    void returnsExistingRoadmapWithoutGeneratingAnotherPlan() throws Exception {
        stubUser("Frontend Developer");
        CareerRoadmap existing = savedRoadmap(List.of(
                new Phase("phase-1", "Close priority gaps", "Description",
                        "Medium", List.of("React"),
                        List.of(new Milestone("m-1", "Learn React", true),
                                new Milestone("m-2", "Build a component", false)))
        ));
        existing.setTargetRole("Frontend Developer");
        existing.setCompletedEvaluationCount(1);
        existing.setResumeAnalysisAvailable(true);
        when(roadmapRepository.findByUserId(7L))
                .thenReturn(Optional.of(existing));

        CareerRoadmapResponse result = service.getRoadmap(7L);

        assertEquals(50, result.completionPercentage());
        assertEquals(1, result.completedMilestones());
        assertEquals("Build a component", result.nextMilestone());
        assertEquals(1, result.completedEvaluationCount());
        verify(skillGapAnalysisService, never()).analyze(7L);
        verify(roadmapRepository, never()).save(any());
    }

    @Test
    void savesMilestoneCompletionAndRejectsUnknownMilestone() throws Exception {
        stubUser("Backend Engineer");
        CareerRoadmap existing = savedRoadmap(List.of(
                new Phase("phase-1", "Close priority gaps", "Description",
                        "High", List.of("SQL"),
                        List.of(new Milestone("milestone-a", "Study SQL", false),
                                new Milestone("milestone-b", "Practice joins", false)))
        ));
        existing.setTargetRole("Backend Engineer");
        when(roadmapRepository.findByUserId(7L))
                .thenReturn(Optional.of(existing));
        when(roadmapRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CareerRoadmapResponse result = service.setMilestoneCompleted(
                7L, "milestone-a", true
        );

        assertEquals(50, result.completionPercentage());
        assertTrue(result.phases().get(0).milestones().get(0).completed());
        verify(roadmapRepository).save(existing);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.setMilestoneCompleted(7L, "unknown", true)
        );
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void refreshesFromLatestEvidenceWhileKeepingCompletedMilestones() {
        stubUser("Backend Engineer");
        AtomicReference<CareerRoadmap> saved = new AtomicReference<>();
        when(roadmapRepository.findByUserId(7L))
                .thenAnswer(invocation -> Optional.ofNullable(saved.get()));
        when(roadmapRepository.save(any()))
                .thenAnswer(invocation -> {
                    CareerRoadmap roadmap = invocation.getArgument(0);
                    saved.set(roadmap);
                    return roadmap;
                });
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(skillGapAnalysis());

        CareerRoadmapResponse initial = service.getRoadmap(7L);
        String firstMilestone = initial.phases().get(0)
                .milestones().get(0).id();
        service.setMilestoneCompleted(7L, firstMilestone, true);

        CareerRoadmapResponse refreshed = service.refreshRoadmap(7L);

        assertTrue(refreshed.phases().get(0).milestones().stream()
                .filter(milestone -> milestone.id().equals(firstMilestone))
                .findFirst()
                .orElseThrow()
                .completed());
        assertEquals(2, refreshed.completedEvaluationCount());
        verify(skillGapAnalysisService, org.mockito.Mockito.times(2))
                .analyze(7L);
    }

    @Test
    void createsRoleSpecificStarterRoadmapWithoutResumeAnalysis() {
        stubUser("Frontend Developer");
        when(roadmapRepository.findByUserId(7L))
                .thenReturn(Optional.empty());
        when(skillGapAnalysisService.analyze(7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No analyzed resume."
                ));
        when(roadmapRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CareerRoadmapResponse result = service.getRoadmap(7L);

        assertFalse(result.resumeAnalysisAvailable());
        assertEquals("Frontend Developer", result.targetRole());
        assertTrue(result.phases().get(1).topics().stream()
                .anyMatch(topic -> topic.contains("components and state")));
        assertTrue(result.phases().get(0).description()
                .contains("no saved profile evidence"));
    }

    @Test
    void requiresTargetRoleBeforeGeneratingRoadmap() {
        stubUser(" ");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getRoadmap(7L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(skillGapAnalysisService, never()).analyze(7L);
    }

    private void stubUser(String targetRole) {
        User user = new User();
        user.setId(7L);
        user.setTargetRole(targetRole);
        when(userRepository.findByIdForUpdate(7L))
                .thenReturn(Optional.of(user));
    }

    private CareerRoadmap savedRoadmap(List<Phase> phases) throws Exception {
        CareerRoadmap roadmap = new CareerRoadmap();
        roadmap.setUserId(7L);
        roadmap.setTargetRole("Role");
        roadmap.setRoadmapData(objectMapper.writeValueAsString(phases));
        roadmap.setGeneratedAt(LocalDateTime.now());
        roadmap.setCompletedEvaluationCount(0);
        roadmap.setResumeAnalysisAvailable(false);
        roadmap.setUpdatedAt(LocalDateTime.now());
        return roadmap;
    }

    private SkillGapAnalysisResponse skillGapAnalysis() {
        SkillGap gap = new SkillGap(
                "Java Collections",
                "INTERVIEW_EVALUATION",
                "High",
                52,
                "Collections evidence",
                "Relevant to backend work",
                List.of("HashMap performance", "ConcurrentHashMap"),
                List.of("Practice a map example"),
                List.of(),
                List.of("Null handling"),
                null
        );
        SkillEvidence java = new SkillEvidence(
                "Java", true, 76, "RESUME_AND_INTERVIEW",
                List.of("Used Java"), List.of()
        );
        return new SkillGapAnalysisResponse(
                "Backend Engineer",
                72,
                1,
                2,
                List.of(java),
                List.of(),
                List.of(gap),
                "",
                LocalDateTime.now().toString()
        );
    }
}
