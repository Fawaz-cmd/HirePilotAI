package com.hirepilot.backend.progress.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Milestone;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Phase;
import com.hirepilot.backend.careerroadmap.entity.CareerRoadmap;
import com.hirepilot.backend.careerroadmap.repository.CareerRoadmapRepository;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.entity.PreparationProgress;
import com.hirepilot.backend.preparation.repository.PreparationProgressRepository;
import com.hirepilot.backend.preparation.service.PreparationHubService;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillEvidence;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.StrengthEvidence;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProgressTrackingServiceTest {

    private final ResumeRepository resumeRepository =
            mock(ResumeRepository.class);
    private final ResumeAnalysisRepository resumeAnalysisRepository =
            mock(ResumeAnalysisRepository.class);
    private final InterviewSessionRepository interviewSessionRepository =
            mock(InterviewSessionRepository.class);
    private final InterviewAnswerRepository interviewAnswerRepository =
            mock(InterviewAnswerRepository.class);
    private final InterviewEvaluationRepository interviewEvaluationRepository =
            mock(InterviewEvaluationRepository.class);
    private final SkillGapAnalysisService skillGapAnalysisService =
            mock(SkillGapAnalysisService.class);
    private final CareerRoadmapRepository careerRoadmapRepository =
            mock(CareerRoadmapRepository.class);
    private final PreparationHubService preparationHubService =
            mock(PreparationHubService.class);
    private final PreparationProgressRepository preparationProgressRepository =
            mock(PreparationProgressRepository.class);
    private final ProgressTrackingService service = new ProgressTrackingService(
            resumeRepository,
            resumeAnalysisRepository,
            interviewSessionRepository,
            interviewAnswerRepository,
            interviewEvaluationRepository,
            skillGapAnalysisService,
            careerRoadmapRepository,
            preparationHubService,
            preparationProgressRepository,
            new ObjectMapper()
    );

    @Test
    void aggregatesUserModuleMetricsAndTimestampedActivities() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 31, 10, 0);
        Resume resume = resume(14L, "resume.pdf", now.minusDays(2));
        ResumeAnalysis resumeAnalysis = resumeAnalysis(
                14L, 84, now.minusDays(1)
        );
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of(resume));
        when(resumeAnalysisRepository.findByResumeIdIn(List.of(14L)))
                .thenReturn(List.of(resumeAnalysis));

        InterviewSession completedSession = interviewSession(
                20L, "COMPLETED", now.minusHours(1), 7.5
        );
        InterviewSession activeSession = interviewSession(
                21L, "ACTIVE", null, null
        );
        when(interviewSessionRepository.findAllByUserId(7L))
                .thenReturn(List.of(completedSession, activeSession));
        when(interviewAnswerRepository.findAllBySessionIdIn(List.of(20L, 21L)))
                .thenReturn(List.of(
                        answer(30L, 20L),
                        answer(31L, 20L),
                        answer(32L, 21L),
                        answer(33L, 20L)
                ));
        when(interviewEvaluationRepository.findAllByAnswerIdInAndStatus(
                List.of(30L, 31L, 32L, 33L), "COMPLETED"
        )).thenReturn(List.of(
                evaluation(30L, "COMPLETED", 8.0),
                evaluation(31L, "COMPLETED", 6.0),
                evaluation(32L, "COMPLETED", null)
        ));

        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(skillGapAnalysis(80));
        when(careerRoadmapRepository.findByUserId(7L))
                .thenReturn(Optional.of(roadmap(now.minusMinutes(20))));
        when(preparationHubService.getHub(7L))
                .thenReturn(new PreparationHubResponse(
                        List.of(), 5, 2, 40
                ));
        when(preparationProgressRepository.findByUserId(7L))
                .thenReturn(List.of(progress(
                        7L, "Java Collections Framework", true,
                        now.minusMinutes(10)
                )));

        ProgressTrackingResponse result = service.getProgress(7L);

        assertEquals(68, result.overallProgressPercentage());
        assertEquals(5, result.contributingMeasures());
        assertTrue(result.resume().analysisCompleted());
        assertEquals(84, result.resume().latestAnalyzedResume()
                .readinessScore());
        assertEquals(1, result.interview().completedSessions());
        assertEquals(2, result.interview().totalSessions());
        assertEquals(3, result.interview().evaluatedAnswers());
        assertEquals(7.0, result.interview().averageEvaluationScore());
        assertEquals(50, result.roadmap().completionPercentage());
        assertEquals(1, result.roadmap().completedMilestones());
        assertEquals(2, result.roadmap().totalMilestones());
        assertEquals("Build integration tests",
                result.roadmap().nextMilestone());
        assertEquals(3, result.preparation().remainingTopics());
        assertEquals(40, result.preparation().completionPercentage());
        assertEquals(List.of("Java", "SQL"),
                result.skillGap().identifiedSkills());
        assertEquals(List.of("Java", "SQL"),
                result.skillGap().strongSkills());
        assertEquals("Spring Boot", result.skillGap().improvementAreas()
                .get(0).name());
        assertEquals("Resume analyzed",
                result.recentActivities().stream()
                        .filter(activity -> activity.type().equals("resume"))
                        .findFirst().orElseThrow().title());
        assertTrue(result.recentActivities().stream()
                .anyMatch(activity ->
                        activity.title().equals("Learning topic completed")));

        verify(resumeRepository)
                .findByUserIdOrderByUploadTimestampDesc(7L);
        verify(interviewSessionRepository).findAllByUserId(7L);
        verify(interviewEvaluationRepository)
                .findAllByAnswerIdInAndStatus(
                        List.of(30L, 31L, 32L, 33L), "COMPLETED"
                );
        verify(careerRoadmapRepository).findByUserId(7L);
        verify(preparationProgressRepository).findByUserId(7L);
    }

    @Test
    void doesNotCountEvaluatedAnswersAsCompletedInterviewSessions() {
        List<InterviewSession> sessions = new ArrayList<>();
        for (long id = 101; id <= 107; id++) {
            sessions.add(interviewSession(id, "ACTIVE", null, null));
        }
        for (long id = 108; id <= 110; id++) {
            sessions.add(interviewSession(
                    id, "QUESTION_GENERATION_FAILED", null, null
            ));
        }
        List<InterviewAnswer> answers = new ArrayList<>();
        List<InterviewEvaluation> evaluations = new ArrayList<>();
        for (long index = 0; index < 17; index++) {
            long answerId = 200 + index;
            long sessionId = 101 + index % 7;
            answers.add(answer(answerId, sessionId));
            evaluations.add(evaluation(
                    answerId, "COMPLETED", 7.0
            ));
        }

        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of());
        when(interviewSessionRepository.findAllByUserId(7L))
                .thenReturn(sessions);
        when(interviewAnswerRepository.findAllBySessionIdIn(
                sessions.stream().map(InterviewSession::getId).toList()
        )).thenReturn(answers);
        when(interviewEvaluationRepository.findAllByAnswerIdInAndStatus(
                answers.stream().map(InterviewAnswer::getId).toList(),
                "COMPLETED"
        )).thenReturn(evaluations);
        when(skillGapAnalysisService.analyze(7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No analysis yet."
                ));
        when(careerRoadmapRepository.findByUserId(7L))
                .thenReturn(Optional.empty());
        when(preparationProgressRepository.findByUserId(7L))
                .thenReturn(List.of());

        ProgressTrackingResponse result = service.getProgress(7L);

        assertEquals(0, result.interview().completedSessions());
        assertEquals(10, result.interview().totalSessions());
        assertEquals(17, result.interview().evaluatedAnswers());
        assertEquals(7.0, result.interview().averageEvaluationScore());
        assertEquals(70, result.overallProgressPercentage());
        assertTrue(result.interview().recentPerformance().isEmpty());
    }

    @Test
    void keepsLatestUploadSeparateFromLatestAnalyzedResume() {
        Resume latestUpload = resume(
                15L, "new-resume.pdf", LocalDateTime.of(2026, 12, 30, 9, 0)
        );
        Resume previouslyAnalyzed = resume(
                14L, "older-resume.pdf", LocalDateTime.of(2026, 12, 1, 9, 0)
        );
        ResumeAnalysis previousAnalysis = resumeAnalysis(
                14L, 82, LocalDateTime.of(2026, 12, 2, 9, 0)
        );
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of(latestUpload, previouslyAnalyzed));
        when(resumeAnalysisRepository.findByResumeIdIn(List.of(15L, 14L)))
                .thenReturn(List.of(previousAnalysis));
        when(interviewSessionRepository.findAllByUserId(7L))
                .thenReturn(List.of());
        when(skillGapAnalysisService.analyze(7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No analysis yet."
                ));
        when(careerRoadmapRepository.findByUserId(7L))
                .thenReturn(Optional.empty());
        when(preparationProgressRepository.findByUserId(7L))
                .thenReturn(List.of());

        ProgressTrackingResponse result = service.getProgress(7L);

        assertFalse(result.resume().latestUploadedResume()
                .analyzedAt() != null);
        assertEquals("new-resume.pdf",
                result.resume().latestUploadedResume().fileName());
        assertEquals("older-resume.pdf",
                result.resume().latestAnalyzedResume().fileName());
        assertEquals(82, result.resume().latestAnalyzedResume()
                .readinessScore());
        assertEquals(0, result.overallProgressPercentage());
        assertEquals(1, result.contributingMeasures());
    }

    @Test
    void handlesMissingModuleDataWithoutInventingScoresOrPercentages() {
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of());
        when(interviewSessionRepository.findAllByUserId(7L))
                .thenReturn(List.of());
        when(skillGapAnalysisService.analyze(7L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No analyzed resume."
                ));
        when(careerRoadmapRepository.findByUserId(7L))
                .thenReturn(Optional.empty());
        when(preparationProgressRepository.findByUserId(7L))
                .thenReturn(List.of());

        ProgressTrackingResponse result = service.getProgress(7L);

        assertNull(result.overallProgressPercentage());
        assertEquals(0, result.contributingMeasures());
        assertFalse(result.resume().resumeUploaded());
        assertNull(result.resume().latestAnalyzedResume());
        assertNull(result.interview().averageEvaluationScore());
        assertNull(result.skillGap());
        assertNull(result.roadmap());
        assertNull(result.preparation());
        assertTrue(result.recentActivities().isEmpty());
        verify(preparationHubService, never()).getHub(7L);
    }

    @Test
    void isolatesAllModuleReadsToTheRequestedUser() {
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(8L))
                .thenReturn(List.of());
        when(interviewSessionRepository.findAllByUserId(8L))
                .thenReturn(List.of());
        when(skillGapAnalysisService.analyze(8L))
                .thenReturn(skillGapAnalysis(65));
        when(careerRoadmapRepository.findByUserId(8L))
                .thenReturn(Optional.empty());
        when(preparationHubService.getHub(8L))
                .thenReturn(new PreparationHubResponse(
                        List.of(), 0, 0, 0
                ));
        when(preparationProgressRepository.findByUserId(8L))
                .thenReturn(List.of());

        ProgressTrackingResponse result = service.getProgress(8L);

        assertEquals(65, result.overallProgressPercentage());
        verify(resumeRepository)
                .findByUserIdOrderByUploadTimestampDesc(8L);
        verify(interviewSessionRepository).findAllByUserId(8L);
        verify(skillGapAnalysisService).analyze(8L);
        verify(careerRoadmapRepository).findByUserId(8L);
        verify(preparationHubService).getHub(8L);
        verify(preparationProgressRepository).findByUserId(8L);
        verify(resumeRepository, never())
                .findByUserIdOrderByUploadTimestampDesc(7L);
        verify(interviewSessionRepository, never()).findAllByUserId(7L);
    }

    private Resume resume(
            Long id,
            String filename,
            LocalDateTime uploadedAt
    ) {
        Resume resume = new Resume();
        resume.setId(id);
        resume.setUserId(7L);
        resume.setOriginalFilename(filename);
        resume.setProcessingStatus("UPLOADED");
        resume.setUploadTimestamp(uploadedAt);
        return resume;
    }

    private ResumeAnalysis resumeAnalysis(
            Long resumeId,
            Integer score,
            LocalDateTime analyzedAt
    ) {
        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setResumeId(resumeId);
        analysis.setResumeScore(score);
        analysis.setCreatedAt(analyzedAt);
        analysis.setUpdatedAt(analyzedAt);
        return analysis;
    }

    private InterviewSession interviewSession(
            Long id,
            String status,
            LocalDateTime completedAt,
            Double score
    ) {
        InterviewSession session = new InterviewSession();
        ReflectionTestUtils.setField(session, "id", id);
        session.setStatus(status);
        session.setTargetRole("Full Stack Java Developer");
        session.setCompletedAt(completedAt);
        session.setOverallScore(score);
        return session;
    }

    private InterviewAnswer answer(Long id, Long sessionId) {
        InterviewAnswer answer = new InterviewAnswer();
        ReflectionTestUtils.setField(answer, "id", id);
        answer.setSessionId(sessionId);
        return answer;
    }

    private InterviewEvaluation evaluation(
            Long answerId,
            String status,
            Double score
    ) {
        InterviewEvaluation evaluation = new InterviewEvaluation();
        evaluation.setAnswerId(answerId);
        evaluation.setStatus(status);
        evaluation.setScore(score);
        return evaluation;
    }

    private SkillGapAnalysisResponse skillGapAnalysis(int readiness) {
        return new SkillGapAnalysisResponse(
                "Full Stack Java Developer",
                readiness,
                2,
                3,
                List.of(
                        new SkillEvidence("Java", true, 80, null,
                                List.of(), List.of()),
                        new SkillEvidence("SQL", true, 60, null,
                                List.of(), List.of())
                ),
                List.of(
                        new StrengthEvidence("Java", "INTERVIEW_EVALUATION"),
                        new StrengthEvidence("SQL", "INTERVIEW_EVALUATION")
                ),
                List.of(new SkillGap(
                        "Spring Boot", "INTERVIEW_EVALUATION", "High",
                        50, null, null, List.of(), List.of(),
                        List.of(), List.of(), null
                )),
                null,
                "2026-12-31"
        );
    }

    private CareerRoadmap roadmap(LocalDateTime updatedAt) throws Exception {
        CareerRoadmap roadmap = new CareerRoadmap();
        roadmap.setUserId(7L);
        roadmap.setTargetRole("Full Stack Java Developer");
        roadmap.setRoadmapData(new ObjectMapper().writeValueAsString(List.of(
                new Phase(
                        "phase-1", "Build", "Build the fundamentals", "High",
                        List.of("Java"),
                        List.of(
                                new Milestone("m1", "Review Java", true),
                                new Milestone(
                                        "m2", "Build integration tests", false
                                )
                        )
                )
        )));
        roadmap.setUpdatedAt(updatedAt);
        return roadmap;
    }

    private PreparationProgress progress(
            Long userId,
            String topicName,
            boolean completed,
            LocalDateTime updatedAt
    ) {
        PreparationProgress progress = new PreparationProgress();
        progress.setUserId(userId);
        progress.setTopicName(topicName);
        progress.setCompleted(completed);
        progress.setUpdatedAt(updatedAt);
        return progress;
    }
}
