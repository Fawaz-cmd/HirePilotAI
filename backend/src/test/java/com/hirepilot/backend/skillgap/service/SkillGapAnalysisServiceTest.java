package com.hirepilot.backend.skillgap.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewQuestion;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewQuestionRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.repository.UserRepository;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillGapAnalysisServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ResumeRepository resumeRepository =
            mock(ResumeRepository.class);
    private final ResumeAnalysisRepository resumeAnalysisRepository =
            mock(ResumeAnalysisRepository.class);
    private final InterviewSessionRepository sessionRepository =
            mock(InterviewSessionRepository.class);
    private final InterviewAnswerRepository answerRepository =
            mock(InterviewAnswerRepository.class);
    private final InterviewEvaluationRepository evaluationRepository =
            mock(InterviewEvaluationRepository.class);
    private final InterviewQuestionRepository questionRepository =
            mock(InterviewQuestionRepository.class);
    private final SkillGapAnalysisService service = new SkillGapAnalysisService(
            userRepository,
            resumeRepository,
            resumeAnalysisRepository,
            sessionRepository,
            answerRepository,
            evaluationRepository,
            questionRepository,
            new ObjectMapper()
    );

    @Test
    void repeatedInterviewWeaknessGetsPriorityAndResumeOnlySkillIsNotUnknown() {
        configureProfile(List.of("Java", "SQL"), List.of("Cloud deployment"));

        InterviewSession session = mock(InterviewSession.class);
        when(session.getId()).thenReturn(41L);
        when(sessionRepository.findAllByUserId(7L)).thenReturn(List.of(session));

        InterviewAnswer first = answer(81L, 41L, 95L);
        InterviewAnswer second = answer(82L, 41L, 96L);
        when(answerRepository.findAllBySessionIdIn(any()))
                .thenReturn(List.of(first, second));

        InterviewQuestion firstQuestion = question(95L,
                "Explain Java garbage collection.");
        InterviewQuestion secondQuestion = question(96L,
                "How does Java garbage collection work?");
        when(questionRepository.findAllById(any()))
                .thenReturn(List.of(firstQuestion, secondQuestion));

        InterviewEvaluation firstEvaluation = evaluation(81L, 4.0, 4.0);
        InterviewEvaluation secondEvaluation = evaluation(82L, 5.0, 5.0);
        when(evaluationRepository.findAllByAnswerIdInAndStatus(any(), eq("COMPLETED")))
                .thenReturn(List.of(firstEvaluation, secondEvaluation));

        SkillGapAnalysisResponse result = service.analyze(7L);

        assertEquals(45, result.readinessScore());
        assertEquals(1, result.completedInterviewCount());
        assertEquals(2, result.completedEvaluationCount());
        assertEquals("Critical", result.skillsRequiringImprovement().stream()
                .filter(gap -> gap.name().equals("Java"))
                .findFirst()
                .orElseThrow()
                .priority());

        SkillGapAnalysisResponse.SkillEvidence sql = result.identifiedSkills()
                .stream()
                .filter(skill -> skill.name().equals("SQL"))
                .findFirst()
                .orElseThrow();
        assertTrue(sql.resumeMentioned());
        assertNull(sql.interviewScore());
        assertFalse(result.skillsRequiringImprovement().stream()
                .anyMatch(gap -> gap.name().equals("SQL")));

        assertEquals("Low", result.skillsRequiringImprovement().stream()
                .filter(gap -> gap.source().equals("RESUME_ANALYSIS"))
                .findFirst()
                .orElseThrow()
                .priority());
    }

    @Test
    void consolidatesCollectionObservationsAndKeepsEvidenceUnderSkill() {
        configureProfile(List.of("Java"), List.of());

        InterviewSession session = mock(InterviewSession.class);
        when(session.getId()).thenReturn(41L);
        when(sessionRepository.findAllByUserId(7L)).thenReturn(List.of(session));
        InterviewAnswer first = answer(81L, 41L, 95L);
        InterviewAnswer second = answer(82L, 41L, 96L);
        when(answerRepository.findAllBySessionIdIn(any()))
                .thenReturn(List.of(first, second));
        List<InterviewQuestion> questions = List.of(
                question(95L, "Explain Java collections and hash tables."),
                question(96L, "How does ConcurrentHashMap work?")
        );
        when(questionRepository.findAllById(any())).thenReturn(questions);
        InterviewEvaluation firstEvaluation = evaluation(
                81L, 4.0, 4.0,
                List.of("Used Java collections effectively"),
                List.of("Legacy Hashtable status",
                        "Null handling in HashMap")
        );
        InterviewEvaluation secondEvaluation = evaluation(
                82L, 5.0, 5.0,
                List.of("Correctly identified Bill Pugh singleton pattern"),
                List.of("HashMap performance and synchronization")
        );
        when(evaluationRepository.findAllByAnswerIdInAndStatus(any(), eq("COMPLETED")))
                .thenReturn(List.of(firstEvaluation, secondEvaluation));

        SkillGapAnalysisResponse result = service.analyze(7L);

        assertEquals(1, result.skillsRequiringImprovement().stream()
                .filter(gap -> gap.name().equals("Java Collections"))
                .count());
        SkillGapAnalysisResponse.SkillGap collections =
                result.skillsRequiringImprovement().stream()
                        .filter(gap -> gap.name().equals("Java Collections"))
                        .findFirst()
                        .orElseThrow();
        assertEquals(3, collections.interviewEvidence().size());
        assertTrue(collections.interviewEvidence().contains(
                "Legacy Hashtable status"));
        assertFalse(result.strongSkills().stream()
                .anyMatch(skill -> skill.name().contains("Correctly")));
        assertFalse(result.strongSkills().stream()
                .anyMatch(skill -> skill.name().equals("Java Collections")));
        assertTrue(result.identifiedSkills().stream()
                .anyMatch(skill -> skill.name().equals("Object-Oriented Design")
                        && skill.interviewStrengths().contains(
                                "Correctly identified Bill Pugh singleton pattern")));
    }

    @Test
    void doesNotInventInterviewReadinessWhenThereAreNoCompletedEvaluations() {
        configureProfile(List.of("Java", "SQL"), List.of());
        when(sessionRepository.findAllByUserId(7L)).thenReturn(List.of());

        SkillGapAnalysisResponse result = service.analyze(7L);

        assertNull(result.readinessScore());
        assertEquals(0, result.completedEvaluationCount());
        assertTrue(result.skillsRequiringImprovement().isEmpty());
        assertTrue(result.identifiedSkills().stream()
                .allMatch(skill -> skill.interviewScore() == null));
        verify(evaluationRepository,
                org.mockito.Mockito.never())
                .findAllByAnswerIdInAndStatus(any(), any());
    }

    @Test
    void normalizesDuplicateAndDescriptiveResumeSkillEntries() {
        configureProfile(
                List.of("Java", "java", "Strong in Java", "C++",
                        "Hands-on experience with React"),
                List.of()
        );
        when(sessionRepository.findAllByUserId(7L)).thenReturn(List.of());

        SkillGapAnalysisResponse result = service.analyze(7L);

        assertEquals(List.of("Java", "C++"), result.identifiedSkills()
                .stream()
                .map(SkillGapAnalysisResponse.SkillEvidence::name)
                .toList());
    }

    @Test
    void usesLatestAnalyzedResumeWhenNewerUploadIsNotAnalyzed() {
        configureProfile(List.of("Java"), List.of());
        Resume newerResume = mock(Resume.class);
        when(newerResume.getId()).thenReturn(13L);
        Resume olderResume = mock(Resume.class);
        when(olderResume.getId()).thenReturn(12L);
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of(newerResume, olderResume));
        when(resumeAnalysisRepository.findByResumeId(13L))
                .thenReturn(Optional.empty());
        when(sessionRepository.findAllByUserId(7L)).thenReturn(List.of());

        SkillGapAnalysisResponse result = service.analyze(7L);

        assertTrue(result.identifiedSkills().stream()
                .anyMatch(skill -> skill.name().equals("Java")));
    }

    @Test
    void malformedResumeAnalysisReturnsControlledClientError() {
        configureProfile(List.of("Java"), List.of());
        ResumeAnalysis malformed = new ResumeAnalysis();
        malformed.setTechnicalSkills("{invalid");
        malformed.setSkillGaps("[]");
        malformed.setStrengths("[]");
        when(resumeAnalysisRepository.findByResumeId(12L))
                .thenReturn(Optional.of(malformed));

        ResponseStatusException exception =
                org.junit.jupiter.api.Assertions.assertThrows(
                        ResponseStatusException.class,
                        () -> service.analyze(7L)
                );

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY,
                exception.getStatusCode());
        assertEquals(
                "Saved analysis data is invalid. Please analyze the resume again.",
                exception.getReason()
        );
    }

    private void configureProfile(
            List<String> skills,
            List<String> gaps
    ) {
        User user = new User();
        user.setId(7L);
        user.setTargetRole("Backend Engineer");
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        Resume resume = mock(Resume.class);
        when(resume.getId()).thenReturn(12L);
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of(resume));

        ResumeAnalysis analysis = new ResumeAnalysis();
        analysis.setTechnicalSkills(writeJson(skills));
        analysis.setSkillGaps(writeJson(gaps));
        analysis.setStrengths(writeJson(List.of("Problem solving")));
        when(resumeAnalysisRepository.findByResumeId(12L))
                .thenReturn(Optional.of(analysis));
    }

    private InterviewAnswer answer(
            Long id,
            Long sessionId,
            Long questionId
    ) {
        InterviewAnswer answer = mock(InterviewAnswer.class);
        when(answer.getId()).thenReturn(id);
        when(answer.getSessionId()).thenReturn(sessionId);
        when(answer.getQuestionId()).thenReturn(questionId);
        return answer;
    }

    private InterviewQuestion question(Long id, String text) {
        InterviewQuestion question = mock(InterviewQuestion.class);
        when(question.getId()).thenReturn(id);
        when(question.getQuestionText()).thenReturn(text);
        return question;
    }

    private InterviewEvaluation evaluation(
            Long answerId,
            double score,
            double technicalAccuracy
    ) {
        return evaluation(answerId, score, technicalAccuracy,
                List.of("Used Java effectively"),
                List.of("Java garbage collection"));
    }

    private InterviewEvaluation evaluation(
            Long answerId,
            double score,
            double technicalAccuracy,
            List<String> strengths,
            List<String> weaknesses
    ) {
        InterviewEvaluation evaluation = new InterviewEvaluation();
        evaluation.setAnswerId(answerId);
        evaluation.setStatus("COMPLETED");
        evaluation.setScore(score);
        evaluation.setTechnicalAccuracy(technicalAccuracy);
        evaluation.setStrengths(writeJson(strengths));
        evaluation.setWeaknesses(writeJson(weaknesses));
        evaluation.setFeedback("{\"improvementSuggestions\":["
                + "\"Review garbage collection trade-offs\"]}");
        return evaluation;
    }

    private String writeJson(Object value) {
        try {
            return new ObjectMapper().writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
