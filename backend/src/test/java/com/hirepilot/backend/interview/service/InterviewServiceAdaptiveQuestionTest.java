package com.hirepilot.backend.interview.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.interview.dto.InterviewAnswerResponse;
import com.hirepilot.backend.interview.dto.SubmitInterviewAnswerRequest;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewQuestion;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewQuestionRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.repository.UserRepository;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewServiceAdaptiveQuestionTest {

    private static final Long SESSION_ID = 8L;
    private static final Long QUESTION_ID = 7L;
    private static final Long ANSWER_ID = 6L;
    private static final Long EVALUATION_ID = 6L;

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ResumeRepository resumeRepository = mock(ResumeRepository.class);
    private final ResumeAnalysisRepository resumeAnalysisRepository =
            mock(ResumeAnalysisRepository.class);
    private final InterviewSessionRepository sessionRepository =
            mock(InterviewSessionRepository.class);
    private final InterviewQuestionRepository questionRepository =
            mock(InterviewQuestionRepository.class);
    private final InterviewAnswerRepository answerRepository =
            mock(InterviewAnswerRepository.class);
    private final InterviewEvaluationRepository evaluationRepository =
            mock(InterviewEvaluationRepository.class);
    private final InterviewAIService interviewAIService =
            mock(InterviewAIService.class);
    private final PlatformTransactionManager transactionManager =
            mock(PlatformTransactionManager.class);

    private InterviewService interviewService;
    private InterviewSession session;
    private InterviewQuestion answeredQuestion;
    private InterviewAnswer answer;
    private InterviewEvaluation evaluation;

    @BeforeEach
    void setUp() {
        reset(
                userRepository,
                resumeRepository,
                resumeAnalysisRepository,
                sessionRepository,
                questionRepository,
                answerRepository,
                evaluationRepository,
                interviewAIService,
                transactionManager
        );
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenAnswer(invocation -> new SimpleTransactionStatus());
        interviewService = new InterviewService(
                userRepository,
                resumeRepository,
                resumeAnalysisRepository,
                sessionRepository,
                questionRepository,
                answerRepository,
                evaluationRepository,
                interviewAIService,
                new ObjectMapper(),
                transactionManager
        );
        ReflectionTestUtils.setField(interviewService, "questionLimit", 10);

        session = new InterviewSession();
        ReflectionTestUtils.setField(session, "id", SESSION_ID);
        session.setUserId(12L);
        session.setResumeAnalysisSnapshot("candidate context");
        session.setTargetRole("Backend Engineer");
        session.setDifficulty("MEDIUM");
        session.setStatus("ACTIVE");
        session.setCurrentQuestionNumber(1);

        answeredQuestion = question(QUESTION_ID, 1, "MEDIUM", "Question one");
        answer = new InterviewAnswer();
        ReflectionTestUtils.setField(answer, "id", ANSWER_ID);
        answer.setSessionId(SESSION_ID);
        answer.setQuestionId(QUESTION_ID);
        answer.setAnswerText("Candidate answer");

        evaluation = new InterviewEvaluation();
        ReflectionTestUtils.setField(evaluation, "id", EVALUATION_ID);
        evaluation.setAnswerId(ANSWER_ID);
        evaluation.setStatus("COMPLETED");
        evaluation.setScore(8.0);
        evaluation.setTechnicalAccuracy(8.0);
        evaluation.setCommunication(8.0);
        evaluation.setRelevance(8.0);
        evaluation.setStrengths("[\"Correct approach\"]");
        evaluation.setWeaknesses("[\"Could add detail\"]");
        evaluation.setFeedback(
                "{\"depthOfUnderstanding\":8,"
                        + "\"improvementSuggestions\":[\"Add detail\"]}"
        );
        evaluation.setIdealAnswerPoints(
                "{\"sampleStrongAnswer\":\"A strong answer\"}"
        );
    }

    @Test
    void returnsAndPersistsHardNextQuestionAfterHighScore() {
        stubCompletedAnswer();
        when(questionRepository.findBySessionIdAndQuestionNumber(
                SESSION_ID, 2
        )).thenReturn(Optional.empty(), Optional.empty());
        when(questionRepository.findAllBySessionIdOrderByQuestionNumberAsc(
                SESSION_ID
        )).thenReturn(List.of(answeredQuestion), List.of(answeredQuestion));
        when(answerRepository.findAllBySessionIdOrderBySubmittedAtAsc(
                SESSION_ID
        )).thenReturn(List.of(answer));
        when(interviewAIService.generateNextQuestion(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("HARD"),
                anyString()
        )).thenReturn("How would you scale this service?");
        when(questionRepository.saveAndFlush(any(InterviewQuestion.class)))
                .thenAnswer(invocation -> {
                    InterviewQuestion saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 4L);
                    return saved;
                });

        InterviewAnswerResponse response = interviewService.submitAnswer(
                SESSION_ID, QUESTION_ID, request(), 12L
        );

        assertEquals("COMPLETED", response.getStatus());
        assertEquals(8.0, response.getScore());
        assertNotNull(response.getNextQuestion());
        assertEquals(4L, response.getNextQuestion().getQuestionId());
        assertEquals(2, response.getNextQuestion().getQuestionNumber());
        assertEquals("HARD", response.getNextQuestion().getDifficulty());
        assertEquals(
                "How would you scale this service?",
                response.getNextQuestion().getQuestionText()
        );
        assertEquals("HARD", session.getDifficulty());
        assertEquals(2, session.getCurrentQuestionNumber());
        assertEquals("ACTIVE", session.getStatus());

        verify(questionRepository).saveAndFlush(any(InterviewQuestion.class));
        verify(interviewAIService).generateNextQuestion(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("HARD"),
                anyString()
        );
        assertEquals("COMPLETED", evaluation.getStatus());
    }

    @Test
    void persistsEvaluationBeforeGeneratingNextQuestion() {
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session));
        when(sessionRepository.findByIdForUpdate(SESSION_ID))
                .thenReturn(Optional.of(session));
        when(sessionRepository.save(any(InterviewSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(questionRepository.findById(QUESTION_ID))
                .thenReturn(Optional.of(answeredQuestion));
        when(questionRepository.findBySessionIdAndQuestionNumber(
                SESSION_ID, 2
        )).thenReturn(Optional.empty(), Optional.empty());
        when(questionRepository.findAllBySessionIdOrderByQuestionNumberAsc(
                SESSION_ID
        )).thenReturn(List.of(answeredQuestion), List.of(answeredQuestion));
        when(questionRepository.saveAndFlush(any(InterviewQuestion.class)))
                .thenAnswer(invocation -> {
                    InterviewQuestion saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 4L);
                    return saved;
                });
        when(answerRepository.findByQuestionId(QUESTION_ID))
                .thenReturn(Optional.empty());
        when(answerRepository.saveAndFlush(any(InterviewAnswer.class)))
                .thenAnswer(invocation -> {
                    answer = invocation.getArgument(0);
                    ReflectionTestUtils.setField(answer, "id", ANSWER_ID);
                    return answer;
                });
        when(answerRepository.findAllBySessionIdOrderBySubmittedAtAsc(
                SESSION_ID
        )).thenAnswer(invocation -> List.of(answer));
        when(evaluationRepository.saveAndFlush(
                any(InterviewEvaluation.class)
        )).thenAnswer(invocation -> {
            evaluation = invocation.getArgument(0);
            ReflectionTestUtils.setField(evaluation, "id", EVALUATION_ID);
            return evaluation;
        });
        when(evaluationRepository.findById(EVALUATION_ID))
                .thenAnswer(invocation -> Optional.of(evaluation));
        when(evaluationRepository.findByAnswerId(ANSWER_ID))
                .thenAnswer(invocation -> Optional.of(evaluation));

        InterviewAIService.AnswerEvaluationResult result =
                evaluationResult(8.0);
        when(interviewAIService.evaluateAnswer(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("Question one"),
                eq("Candidate answer")
        )).thenReturn(result);
        when(interviewAIService.generateNextQuestion(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("HARD"),
                anyString()
        )).thenReturn("How would you scale this service?");

        InterviewAnswerResponse response = interviewService.submitAnswer(
                SESSION_ID, QUESTION_ID, request(), 12L
        );

        assertEquals("COMPLETED", evaluation.getStatus());
        assertNotNull(response.getNextQuestion());
        assertEquals(2, response.getNextQuestion().getQuestionNumber());
        assertEquals("HARD", response.getNextQuestion().getDifficulty());
        var callOrder = inOrder(
                evaluationRepository,
                interviewAIService,
                questionRepository
        );
        callOrder.verify(evaluationRepository).save(
                any(InterviewEvaluation.class)
        );
        callOrder.verify(interviewAIService).generateNextQuestion(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("HARD"),
                anyString()
        );
        callOrder.verify(questionRepository).saveAndFlush(
                any(InterviewQuestion.class)
        );
    }

    @Test
    void returnsPreviouslyGeneratedQuestionWithoutGeneratingADuplicate() {
        stubCompletedAnswer();
        InterviewQuestion existingNextQuestion =
                question(4L, 2, "HARD", "Already generated question");
        session.setCurrentQuestionNumber(2);
        when(questionRepository.findById(QUESTION_ID))
                .thenReturn(Optional.of(answeredQuestion));
        when(questionRepository.findBySessionIdAndQuestionNumber(
                SESSION_ID, 2
        )).thenReturn(Optional.of(existingNextQuestion));

        InterviewAnswerResponse response = interviewService.submitAnswer(
                SESSION_ID, QUESTION_ID, request(), 12L
        );

        assertNotNull(response.getNextQuestion());
        assertEquals(4L, response.getNextQuestion().getQuestionId());
        assertEquals(
                "Already generated question",
                response.getNextQuestion().getQuestionText()
        );
        verify(interviewAIService, never()).generateNextQuestion(
                anyString(), anyString(), anyString(), anyString(), anyString()
        );
        verify(questionRepository, never())
                .saveAndFlush(any(InterviewQuestion.class));
    }

    @Test
    void retriesGenerationWithoutReevaluatingOrDuplicatingTheAnswer() {
        stubCompletedAnswer();
        when(questionRepository.findBySessionIdAndQuestionNumber(
                SESSION_ID, 2
        )).thenReturn(Optional.empty());
        when(questionRepository.findAllBySessionIdOrderByQuestionNumberAsc(
                SESSION_ID
        )).thenReturn(List.of(answeredQuestion));
        when(answerRepository.findAllBySessionIdOrderBySubmittedAtAsc(
                SESSION_ID
        )).thenReturn(List.of(answer));
        when(questionRepository.saveAndFlush(any(InterviewQuestion.class)))
                .thenAnswer(invocation -> {
                    InterviewQuestion saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 4L);
                    return saved;
                });
        InterviewAIService.InterviewQuestionException transientFailure =
                mock(InterviewAIService.InterviewQuestionException.class);
        when(interviewAIService.generateNextQuestion(
                anyString(), anyString(), anyString(), anyString(), anyString()
        )).thenThrow(transientFailure)
                .thenReturn("A different follow-up question?");

        assertThrows(
                InterviewService.NextQuestionGenerationFailedException.class,
                () -> interviewService.submitAnswer(
                        SESSION_ID, QUESTION_ID, request(), 12L
                )
        );

        assertEquals("COMPLETED", evaluation.getStatus());
        assertEquals("QUESTION_GENERATION_FAILED", session.getStatus());
        assertEquals(1, session.getQuestionGenerationAttemptCount());
        assertNotNull(session.getQuestionGenerationRetryAt());

        InterviewAnswerResponse retried = interviewService.submitAnswer(
                SESSION_ID, QUESTION_ID, request(), 12L
        );

        assertEquals("COMPLETED", evaluation.getStatus());
        assertNotNull(retried.getNextQuestion());
        assertEquals(2, retried.getNextQuestion().getQuestionNumber());
        assertEquals("A different follow-up question?",
                retried.getNextQuestion().getQuestionText());
        assertEquals("ACTIVE", session.getStatus());
        verify(interviewAIService, never()).evaluateAnswer(
                anyString(), anyString(), anyString(), anyString(), anyString()
        );
        verify(interviewAIService, times(2)).generateNextQuestion(
                anyString(), anyString(), anyString(), anyString(), anyString()
        );
        verify(answerRepository, never())
                .saveAndFlush(any(InterviewAnswer.class));
        verify(questionRepository, times(1))
                .saveAndFlush(any(InterviewQuestion.class));
    }

    @Test
    void retriesFailedEvaluationUsingTheExistingAnswerAndEvaluation() {
        evaluation.setStatus("FAILED");
        evaluation.setAttemptCount(1);
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session));
        when(questionRepository.findById(QUESTION_ID))
                .thenReturn(Optional.of(answeredQuestion));
        when(answerRepository.findByQuestionId(QUESTION_ID))
                .thenReturn(Optional.of(answer));
        when(evaluationRepository.findByAnswerId(ANSWER_ID))
                .thenReturn(Optional.of(evaluation));
        when(evaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Optional.of(evaluation));
        InterviewAIService.AnswerEvaluationException aiFailure =
                mock(InterviewAIService.AnswerEvaluationException.class);
        when(aiFailure.getHttpStatus()).thenReturn(400);
        when(interviewAIService.evaluateAnswer(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("Question one"),
                eq("Candidate answer")
        )).thenThrow(aiFailure);

        InterviewService.AnswerEvaluationFailedException failure =
                assertThrows(
                        InterviewService.AnswerEvaluationFailedException.class,
                        () -> interviewService.submitAnswer(
                                SESSION_ID, QUESTION_ID, request(), 12L
                        )
                );

        assertEquals(ANSWER_ID, failure.getAnswerId());
        assertEquals(EVALUATION_ID, failure.getEvaluationId());
        assertEquals(400, failure.getHttpStatus());
        assertEquals("FAILED", evaluation.getStatus());
        assertEquals(2, evaluation.getAttemptCount());
        verify(answerRepository, never())
                .saveAndFlush(any(InterviewAnswer.class));
        verify(evaluationRepository, never())
                .saveAndFlush(any(InterviewEvaluation.class));
        verify(evaluationRepository, times(2)).save(evaluation);
        verify(interviewAIService).evaluateAnswer(
                eq("candidate context"),
                eq("Backend Engineer"),
                eq("MEDIUM"),
                eq("Question one"),
                eq("Candidate answer")
        );
    }

    @Test
    void requestUserIdCannotAuthorizeAnsweringAnotherUsersSession() {
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> interviewService.submitAnswer(
                        SESSION_ID, QUESTION_ID, request(), 99L
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(questionRepository, never()).findById(QUESTION_ID);
        verify(answerRepository, never()).findByQuestionId(QUESTION_ID);
        verify(interviewAIService, never()).evaluateAnswer(
                anyString(), anyString(), anyString(), anyString(), anyString()
        );
    }

    @Test
    void interviewSessionIsOnlyReturnedToItsOwner() {
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> interviewService.getSession(SESSION_ID, 99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private void stubCompletedAnswer() {
        when(sessionRepository.findById(SESSION_ID))
                .thenReturn(Optional.of(session));
        when(sessionRepository.findByIdForUpdate(SESSION_ID))
                .thenReturn(Optional.of(session));
        when(questionRepository.findById(QUESTION_ID))
                .thenReturn(Optional.of(answeredQuestion));
        when(answerRepository.findByQuestionId(QUESTION_ID))
                .thenReturn(Optional.of(answer));
        when(evaluationRepository.findByAnswerId(ANSWER_ID))
                .thenReturn(Optional.of(evaluation));
        when(evaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Optional.of(evaluation));
        when(sessionRepository.save(any(InterviewSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private SubmitInterviewAnswerRequest request() {
        SubmitInterviewAnswerRequest request =
                new SubmitInterviewAnswerRequest();
        request.setUserId(12L);
        request.setAnswerText("Candidate answer");
        return request;
    }

    private InterviewAIService.AnswerEvaluationResult evaluationResult(
            double score
    ) {
        InterviewAIService.AnswerEvaluationResult result =
                new InterviewAIService.AnswerEvaluationResult();
        result.setScore(score);
        result.setTechnicalCorrectness(score);
        result.setDepthOfUnderstanding(score);
        result.setClarity(score);
        result.setRelevance(score);
        result.setStrengths(List.of("Correct approach"));
        result.setMissingConcepts(List.of("Could add detail"));
        result.setImprovementSuggestions(List.of("Add detail"));
        result.setSampleStrongAnswer("A strong answer");
        return result;
    }

    private InterviewQuestion question(
            Long id,
            int number,
            String difficulty,
            String text
    ) {
        InterviewQuestion question = new InterviewQuestion();
        ReflectionTestUtils.setField(question, "id", id);
        question.setSessionId(SESSION_ID);
        question.setQuestionNumber(number);
        question.setDifficulty(difficulty);
        question.setQuestionText(text);
        question.setQuestionType(number == 1 ? "INITIAL" : "ADAPTIVE");
        question.setStatus("ACTIVE");
        question.setCreatedAt(LocalDateTime.now());
        return question;
    }
}
