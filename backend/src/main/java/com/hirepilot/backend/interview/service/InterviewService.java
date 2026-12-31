package com.hirepilot.backend.interview.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.interview.dto.InterviewAnswerResponse;
import com.hirepilot.backend.interview.dto.InterviewQuestionDTO;
import com.hirepilot.backend.interview.dto.InterviewSessionDTO;
import com.hirepilot.backend.interview.dto.InterviewSessionResponse;
import com.hirepilot.backend.interview.dto.StartInterviewRequest;
import com.hirepilot.backend.interview.dto.SubmitInterviewAnswerRequest;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewQuestion;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewQuestionRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class InterviewService {

    private static final Logger logger =
            LoggerFactory.getLogger(InterviewService.class);
    private static final String QUESTION_GENERATION_PENDING =
            "QUESTION_GENERATION_PENDING";
    private static final String QUESTION_GENERATION_FAILED =
            "QUESTION_GENERATION_FAILED";
    private static final String ACTIVE = "ACTIVE";

    private final UserRepository userRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository sessionRepository;
    private final InterviewQuestionRepository questionRepository;
    private final InterviewAnswerRepository answerRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final InterviewAIService interviewAIService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Value("${hirepilot.interview.question-limit:10}")
    private int questionLimit;

    public InterviewService(
            UserRepository userRepository,
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository sessionRepository,
            InterviewQuestionRepository questionRepository,
            InterviewAnswerRepository answerRepository,
            InterviewEvaluationRepository evaluationRepository,
            InterviewAIService interviewAIService,
            ObjectMapper objectMapper,
            org.springframework.transaction.PlatformTransactionManager
                    transactionManager
    ) {
        this.userRepository = userRepository;
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.answerRepository = answerRepository;
        this.evaluationRepository = evaluationRepository;
        this.interviewAIService = interviewAIService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public InterviewSessionResponse startInterview(
            StartInterviewRequest request,
            Long authenticatedUserId
    ) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found."
                ));

        Resume resume = resumeRepository.findById(request.getResumeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Resume not found."
                ));

        if (!resume.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Resume not found for this user."
            );
        }

        ResumeAnalysis analysis = resumeAnalysisRepository
                .findByResumeId(resume.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resume analysis not found for this resume."
                ));

        InterviewSession session = createPendingSession(
                request, authenticatedUserId, resume, analysis
        );

        String question;
        try {
            question = interviewAIService.generateInitialQuestion(
                    session.getResumeAnalysisSnapshot(),
                    session.getTargetRole(),
                    session.getDifficulty()
            );
        } catch (InterviewAIService.InterviewQuestionException exception) {
            markGenerationFailed(session.getId(), exception.getMessage());
            throw new InterviewGenerationFailedException(session.getId());
        }

        try {
            activateSessionWithInitialQuestion(session.getId(), question);
        } catch (DataIntegrityViolationException exception) {
            Optional<InterviewQuestion> existingQuestion =
                    questionRepository.findBySessionIdAndQuestionNumber(
                            session.getId(), 1
                    );
            if (existingQuestion.isEmpty()) {
                markGenerationFailed(
                        session.getId(),
                        "Initial interview question could not be saved."
                );
                throw new InterviewGenerationFailedException(session.getId());
            }
        }

        return getSession(session.getId(), authenticatedUserId);
    }

    public InterviewSessionResponse getSession(
            Long sessionId,
            Long authenticatedUserId
    ) {
        InterviewSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found."
                ));
        if (!authenticatedUserId.equals(session.getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Interview session not found."
            );
        }

        return toResponse(session);
    }

    public InterviewAnswerResponse submitAnswer(
            Long sessionId,
            Long questionId,
            SubmitInterviewAnswerRequest request,
            Long authenticatedUserId
    ) {
        AnswerSubmissionContext context;
        try {
            context = persistAnswerAndPendingEvaluation(
                    sessionId,
                    questionId,
                    request,
                    authenticatedUserId
            );
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This interview question has already been answered."
            );
        }

        if (context.existingResponse() != null) {
            context.existingResponse().setNextQuestion(generateNextQuestion(
                    sessionId, questionId, context.evaluationId()
            ));
            return context.existingResponse();
        }

        try {
            InterviewAIService.AnswerEvaluationResult result =
                    interviewAIService.evaluateAnswer(
                            context.resumeAnalysisSnapshot(),
                            context.targetRole(),
                            context.difficulty(),
                            context.questionText(),
                            context.answerText()
                    );
            persistCompletedEvaluation(context.evaluationId(), result);
            InterviewQuestionDTO nextQuestion = generateNextQuestion(
                    sessionId, questionId, context.evaluationId()
            );
            InterviewAnswerResponse response = toAnswerResponse(
                    context.answerId(), context.evaluationId(), result
            );
            response.setNextQuestion(nextQuestion);
            return response;
        } catch (InterviewAIService.AnswerEvaluationException exception) {
            persistFailedEvaluation(context.evaluationId());
            throw new AnswerEvaluationFailedException(
                    context.answerId(),
                    context.evaluationId(),
                    exception.getHttpStatus()
            );
        } catch (NextQuestionGenerationFailedException
                 | NextQuestionGenerationInProgressException exception) {
            throw exception;
        }
    }

    private AnswerSubmissionContext persistAnswerAndPendingEvaluation(
            Long sessionId,
            Long questionId,
            SubmitInterviewAnswerRequest request,
            Long authenticatedUserId
    ) {
        return transactionTemplate.execute(status -> {
            InterviewSession session = sessionRepository.findById(sessionId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Interview session not found."
                    ));

            if (!authenticatedUserId.equals(session.getUserId())) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found."
                );
            }

            boolean retryingNextQuestion = (
                    "QUESTION_GENERATION_FAILED".equals(session.getStatus())
                            || "QUESTION_GENERATION_PENDING".equals(
                            session.getStatus()
                    )
            ) && answerRepository.findByQuestionId(questionId).isPresent();
            if (!ACTIVE.equals(session.getStatus())
                    && !retryingNextQuestion) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Interview session is not active."
                );
            }

            InterviewQuestion question = questionRepository.findById(questionId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Interview question not found."
                    ));

            if (!sessionId.equals(question.getSessionId())) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview question not found for this session."
                );
            }

            String answerText = request.getAnswerText().trim();
            if (answerText.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Answer must not be blank."
                );
            }

            Optional<InterviewAnswer> existingAnswer =
                    answerRepository.findByQuestionId(questionId);
            if (existingAnswer.isPresent()) {
                InterviewAnswer answer = existingAnswer.get();
                InterviewEvaluation evaluation = evaluationRepository
                        .findByAnswerId(answer.getId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "Interview evaluation could not be found."
                        ));

                if ("COMPLETED".equals(evaluation.getStatus())) {
                    return new AnswerSubmissionContext(
                            answer.getId(),
                            evaluation.getId(),
                            null,
                            null,
                            null,
                            null,
                            null,
                            toAnswerResponse(evaluation, answer.getId())
                    );
                }

                if ("PENDING".equals(evaluation.getStatus())
                        || "PROCESSING".equals(evaluation.getStatus())) {
                    throw new EvaluationInProgressException(
                            answer.getId(), evaluation.getId()
                    );
                }

                if (!"FAILED".equals(evaluation.getStatus())) {
                    throw new EvaluationInProgressException(
                            answer.getId(), evaluation.getId()
                    );
                }

                evaluation.setStatus("PROCESSING");
                evaluation.setUpdatedAt(LocalDateTime.now());
                evaluationRepository.save(evaluation);
                return new AnswerSubmissionContext(
                        answer.getId(),
                        evaluation.getId(),
                        session.getResumeAnalysisSnapshot(),
                        session.getTargetRole(),
                        session.getDifficulty(),
                        question.getQuestionText(),
                        answer.getAnswerText(),
                        null
                );
            }

            LocalDateTime now = LocalDateTime.now();
            InterviewAnswer answer = new InterviewAnswer();
            answer.setQuestionId(questionId);
            answer.setSessionId(sessionId);
            answer.setAnswerText(answerText);
            answer.setSubmittedAt(now);
            answer.setResponseTimeSeconds(request.getResponseTimeSeconds());
            answer.setAttemptNumber(1);
            answerRepository.saveAndFlush(answer);

            InterviewEvaluation evaluation = new InterviewEvaluation();
            evaluation.setAnswerId(answer.getId());
            evaluation.setStatus("PROCESSING");
            evaluation.setAttemptCount(0);
            evaluation.setCreatedAt(now);
            evaluation.setUpdatedAt(now);
            evaluationRepository.saveAndFlush(evaluation);

            return new AnswerSubmissionContext(
                    answer.getId(),
                    evaluation.getId(),
                    session.getResumeAnalysisSnapshot(),
                    session.getTargetRole(),
                    session.getDifficulty(),
                    question.getQuestionText(),
                    answerText,
                    null
            );
        });
    }

    private InterviewQuestionDTO generateNextQuestion(
            Long sessionId,
            Long answeredQuestionId,
            Long evaluationId
    ) {
        AdaptiveQuestionContext context =
                claimNextQuestionGeneration(
                        sessionId, answeredQuestionId, evaluationId
                );
        if (context == null) {
            return findNextQuestion(sessionId, answeredQuestionId);
        }

        String questionText;
        try {
            questionText = interviewAIService.generateNextQuestion(
                    context.resumeAnalysisSnapshot(),
                    context.targetRole(),
                    context.currentDifficulty(),
                    context.nextDifficulty(),
                    context.interviewHistory()
            );
        } catch (InterviewAIService.InterviewQuestionException exception) {
            logger.warn(
                    "Adaptive question generation failed: sessionId={}, "
                            + "evaluationId={}, exceptionClass={}, "
                            + "httpStatus={}, timeout={}",
                    sessionId,
                    evaluationId,
                    exception.getExceptionClass(),
                    exception.getHttpStatus(),
                    exception.isTimeout()
            );
            markNextQuestionGenerationFailed(sessionId);
            throw new NextQuestionGenerationFailedException(
                    sessionId, context.evaluationId()
            );
        }

        try {
            return persistNextQuestion(context, questionText);
        } catch (DuplicateQuestionException exception) {
            logger.warn(
                    "Adaptive question rejected as duplicate: sessionId={}, "
                            + "evaluationId={}",
                    sessionId,
                    evaluationId
            );
            markNextQuestionGenerationFailed(sessionId);
            throw new NextQuestionGenerationFailedException(
                    sessionId, context.evaluationId()
            );
        } catch (DataAccessException exception) {
            Optional<InterviewQuestion> persistedQuestion =
                    questionRepository.findBySessionIdAndQuestionNumber(
                            sessionId, context.nextQuestionNumber()
                    );
            if (persistedQuestion.isPresent()) {
                return toQuestionResponse(persistedQuestion.get());
            }
            logger.warn(
                    "Adaptive question persistence failed: sessionId={}, "
                            + "evaluationId={}, exceptionClass={}",
                    sessionId,
                    evaluationId,
                    exception.getClass().getName()
            );
            markNextQuestionGenerationFailed(sessionId);
            throw new NextQuestionGenerationFailedException(
                    sessionId, context.evaluationId()
            );
        }
    }

    private InterviewQuestionDTO findNextQuestion(
            Long sessionId,
            Long answeredQuestionId
    ) {
        InterviewQuestion answeredQuestion = questionRepository.findById(
                answeredQuestionId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Interview question not found."
        ));
        if (!sessionId.equals(answeredQuestion.getSessionId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Interview question not found for this session."
            );
        }

        return questionRepository.findBySessionIdAndQuestionNumber(
                        sessionId, answeredQuestion.getQuestionNumber() + 1
                )
                .map(this::toQuestionResponse)
                .orElse(null);
    }

    private AdaptiveQuestionContext claimNextQuestionGeneration(
            Long sessionId,
            Long answeredQuestionId,
            Long evaluationId
    ) {
        return transactionTemplate.execute(status -> {
            if (questionLimit < 1) {
                throw new IllegalStateException(
                        "hirepilot.interview.question-limit must be positive."
                );
            }

            InterviewSession session = sessionRepository.findByIdForUpdate(
                    sessionId
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Interview session not found."
            ));
            InterviewQuestion answeredQuestion = questionRepository.findById(
                    answeredQuestionId
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Interview question not found."
            ));
            if (!sessionId.equals(answeredQuestion.getSessionId())) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview question not found for this session."
                );
            }

            InterviewEvaluation evaluation = evaluationRepository.findById(
                    evaluationId
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Interview evaluation could not be found."
            ));
            if (!"COMPLETED".equals(evaluation.getStatus())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Interview evaluation is not complete."
                );
            }

            if ("COMPLETED".equals(session.getStatus())) {
                return null;
            }

            int answeredQuestionNumber = answeredQuestion.getQuestionNumber();
            int nextQuestionNumber = answeredQuestionNumber + 1;
            Optional<InterviewQuestion> existingNextQuestion =
                    questionRepository.findBySessionIdAndQuestionNumber(
                            sessionId, nextQuestionNumber
                    );
            if (session.getCurrentQuestionNumber() > answeredQuestionNumber
                    || existingNextQuestion.isPresent()) {
                return null;
            }

            if ("QUESTION_GENERATION_PENDING".equals(session.getStatus())) {
                throw new NextQuestionGenerationInProgressException(
                        sessionId, evaluationId
                );
            }
            if (!"ACTIVE".equals(session.getStatus())
                    && !"QUESTION_GENERATION_FAILED".equals(
                    session.getStatus()
            )) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Interview session is not ready for the next question."
                );
            }

            if (answeredQuestionNumber >= questionLimit) {
                session.setCurrentQuestionNumber(answeredQuestionNumber);
                session.setStatus("COMPLETED");
                session.setCompletedAt(LocalDateTime.now());
                session.setUpdatedAt(LocalDateTime.now());
                sessionRepository.save(session);
                return null;
            }

            String currentDifficulty = session.getDifficulty();
            String nextDifficulty = "QUESTION_GENERATION_FAILED".equals(
                    session.getStatus()
            )
                    ? currentDifficulty
                    : adaptDifficulty(
                            currentDifficulty, evaluation.getScore()
                    );
            String history = buildInterviewHistory(sessionId);
            session.setDifficulty(nextDifficulty);
            session.setStatus("QUESTION_GENERATION_PENDING");
            session.setQuestionGenerationLastError(null);
            session.setQuestionGenerationRetryAt(null);
            session.setUpdatedAt(LocalDateTime.now());
            sessionRepository.save(session);

            return new AdaptiveQuestionContext(
                    sessionId,
                    evaluationId,
                    answeredQuestion.getId(),
                    nextQuestionNumber,
                    session.getResumeAnalysisSnapshot(),
                    session.getTargetRole(),
                    currentDifficulty,
                    nextDifficulty,
                    history
            );
        });
    }

    private InterviewQuestionDTO persistNextQuestion(
            AdaptiveQuestionContext context,
            String questionText
    ) {
        return transactionTemplate.execute(status -> {
            InterviewSession session = sessionRepository.findByIdForUpdate(
                    context.sessionId()
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Interview session not found."
            ));

            Optional<InterviewQuestion> existingQuestion =
                    questionRepository.findBySessionIdAndQuestionNumber(
                            context.sessionId(), context.nextQuestionNumber()
                    );
            if (existingQuestion.isPresent()) {
                session.setCurrentQuestionNumber(
                        context.nextQuestionNumber()
                );
                session.setStatus(ACTIVE);
                session.setUpdatedAt(LocalDateTime.now());
                sessionRepository.save(session);
                return toQuestionResponse(existingQuestion.get());
            }

            String normalizedQuestion = normalizeQuestion(questionText);
            boolean repeatedQuestion = questionRepository
                    .findAllBySessionIdOrderByQuestionNumberAsc(
                            context.sessionId()
                    )
                    .stream()
                    .anyMatch(question -> normalizeQuestion(
                            question.getQuestionText()
                    ).equals(normalizedQuestion));
            if (repeatedQuestion) {
                throw new DuplicateQuestionException();
            }

            InterviewQuestion nextQuestion = new InterviewQuestion();
            nextQuestion.setSessionId(context.sessionId());
            nextQuestion.setQuestionNumber(context.nextQuestionNumber());
            nextQuestion.setQuestionText(questionText);
            nextQuestion.setQuestionType("ADAPTIVE");
            nextQuestion.setDifficulty(context.nextDifficulty());
            nextQuestion.setParentQuestionId(context.parentQuestionId());
            nextQuestion.setGenerationReason(
                    "Generated from the completed answer evaluation."
            );
            nextQuestion.setStatus(ACTIVE);
            nextQuestion.setCreatedAt(LocalDateTime.now());
            questionRepository.saveAndFlush(nextQuestion);

            session.setCurrentQuestionNumber(context.nextQuestionNumber());
            session.setStatus(ACTIVE);
            session.setQuestionGenerationLastError(null);
            session.setQuestionGenerationRetryAt(null);
            session.setUpdatedAt(LocalDateTime.now());
            sessionRepository.save(session);
            return toQuestionResponse(nextQuestion);
        });
    }

    private void markNextQuestionGenerationFailed(Long sessionId) {
        transactionTemplate.executeWithoutResult(status -> {
            InterviewSession session = sessionRepository.findByIdForUpdate(
                    sessionId
            ).orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Interview session not found."
            ));
            session.setStatus("QUESTION_GENERATION_FAILED");
            session.setQuestionGenerationAttemptCount(
                    Optional.ofNullable(
                            session.getQuestionGenerationAttemptCount()
                    ).orElse(0) + 1
            );
            session.setQuestionGenerationLastError(
                    "Next interview question generation failed."
            );
            session.setQuestionGenerationRetryAt(
                    LocalDateTime.now().plusMinutes(5)
            );
            session.setUpdatedAt(LocalDateTime.now());
            sessionRepository.save(session);
        });
    }

    private String buildInterviewHistory(Long sessionId) {
        List<InterviewQuestion> questions =
                questionRepository.findAllBySessionIdOrderByQuestionNumberAsc(
                        sessionId
                );
        Map<Long, InterviewAnswer> answersByQuestionId = new LinkedHashMap<>();
        for (InterviewAnswer answer :
                answerRepository.findAllBySessionIdOrderBySubmittedAtAsc(
                        sessionId
                )) {
            answersByQuestionId.put(answer.getQuestionId(), answer);
        }

        StringBuilder history = new StringBuilder();
        for (InterviewQuestion question : questions) {
            history.append("Question #")
                    .append(question.getQuestionNumber())
                    .append(" [")
                    .append(question.getDifficulty())
                    .append("]: ")
                    .append(question.getQuestionText())
                    .append('\n');

            InterviewAnswer answer = answersByQuestionId.get(question.getId());
            if (answer == null) {
                history.append("Answer: not submitted yet\n\n");
                continue;
            }

            history.append("Answer: ")
                    .append(answer.getAnswerText())
                    .append('\n');
            evaluationRepository.findByAnswerId(answer.getId())
                    .ifPresent(evaluation -> history
                            .append("Evaluation score: ")
                            .append(evaluation.getScore())
                            .append('\n')
                            .append("Strengths: ")
                            .append(evaluation.getStrengths())
                            .append('\n')
                            .append("Missing concepts: ")
                            .append(evaluation.getWeaknesses())
                            .append("\n\n"));
        }
        return history.toString();
    }

    private String adaptDifficulty(String difficulty, Double score) {
        if (score == null) {
            return difficulty;
        }
        if (score >= 8) {
            return increaseDifficulty(difficulty);
        }
        if (score < 5) {
            return decreaseDifficulty(difficulty);
        }
        return difficulty;
    }

    private String increaseDifficulty(String difficulty) {
        return switch (difficulty) {
            case "EASY" -> "MEDIUM";
            case "MEDIUM" -> "HARD";
            default -> "HARD";
        };
    }

    private String decreaseDifficulty(String difficulty) {
        return switch (difficulty) {
            case "HARD" -> "MEDIUM";
            case "MEDIUM" -> "EASY";
            default -> "EASY";
        };
    }

    private String normalizeQuestion(String question) {
        return question == null
                ? ""
                : question.trim().replaceAll("\\s+", " ")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private void persistCompletedEvaluation(
            Long evaluationId,
            InterviewAIService.AnswerEvaluationResult result
    ) {
        transactionTemplate.executeWithoutResult(status -> {
            InterviewEvaluation evaluation = evaluationRepository
                    .findById(evaluationId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "Interview evaluation could not be found."
                    ));
            Map<String, Object> feedback = new LinkedHashMap<>();
            feedback.put(
                    "depthOfUnderstanding",
                    result.getDepthOfUnderstanding()
            );
            feedback.put(
                    "improvementSuggestions",
                    result.getImprovementSuggestions()
            );

            Map<String, Object> sampleAnswer = new LinkedHashMap<>();
            sampleAnswer.put("sampleStrongAnswer", result.getSampleStrongAnswer());

            evaluation.setStatus("COMPLETED");
            evaluation.setScore(result.getScore());
            evaluation.setTechnicalAccuracy(
                    result.getTechnicalCorrectness()
            );
            evaluation.setCommunication(result.getClarity());
            evaluation.setRelevance(result.getRelevance());
            evaluation.setStrengths(toJson(result.getStrengths()));
            evaluation.setWeaknesses(toJson(result.getMissingConcepts()));
            evaluation.setFeedback(toJson(feedback));
            evaluation.setIdealAnswerPoints(toJson(sampleAnswer));
            evaluation.setFollowUpNeeded(false);
            evaluation.setAttemptCount(
                    Optional.ofNullable(evaluation.getAttemptCount())
                            .orElse(0) + 1
            );
            evaluation.setLastError(null);
            evaluation.setNextRetryAt(null);
            evaluation.setUpdatedAt(LocalDateTime.now());
            evaluationRepository.save(evaluation);
        });
    }

    private void persistFailedEvaluation(Long evaluationId) {
        transactionTemplate.executeWithoutResult(status -> {
            InterviewEvaluation evaluation = evaluationRepository
                    .findById(evaluationId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "Interview evaluation could not be found."
                    ));
            evaluation.setStatus("FAILED");
            evaluation.setAttemptCount(
                    Optional.ofNullable(evaluation.getAttemptCount())
                            .orElse(0) + 1
            );
            evaluation.setLastError("Interview answer evaluation failed.");
            evaluation.setNextRetryAt(
                    LocalDateTime.now().plusMinutes(5)
            );
            evaluation.setUpdatedAt(LocalDateTime.now());
            evaluationRepository.save(evaluation);
        });
    }

    private InterviewAnswerResponse toAnswerResponse(
            Long answerId,
            Long evaluationId,
            InterviewAIService.AnswerEvaluationResult result
    ) {
        InterviewAnswerResponse response = new InterviewAnswerResponse();
        response.setAnswerId(answerId);
        response.setEvaluationId(evaluationId);
        response.setStatus("COMPLETED");
        response.setScore(result.getScore());
        response.setTechnicalCorrectness(result.getTechnicalCorrectness());
        response.setDepthOfUnderstanding(result.getDepthOfUnderstanding());
        response.setClarity(result.getClarity());
        response.setRelevance(result.getRelevance());
        response.setStrengths(result.getStrengths());
        response.setMissingConcepts(result.getMissingConcepts());
        response.setImprovementSuggestions(
                result.getImprovementSuggestions()
        );
        response.setSampleStrongAnswer(result.getSampleStrongAnswer());
        return response;
    }

    private InterviewAnswerResponse toAnswerResponse(
            InterviewEvaluation evaluation,
            Long answerId
    ) {
        try {
            JsonNode feedback = objectMapper.readTree(evaluation.getFeedback());
            JsonNode idealAnswer = objectMapper.readTree(
                    evaluation.getIdealAnswerPoints()
            );
            InterviewAnswerResponse response = new InterviewAnswerResponse();
            response.setAnswerId(answerId);
            response.setEvaluationId(evaluation.getId());
            response.setStatus(evaluation.getStatus());
            response.setScore(evaluation.getScore());
            response.setTechnicalCorrectness(
                    evaluation.getTechnicalAccuracy()
            );
            response.setDepthOfUnderstanding(
                    feedback.path("depthOfUnderstanding").asDouble()
            );
            response.setClarity(evaluation.getCommunication());
            response.setRelevance(evaluation.getRelevance());
            response.setStrengths(readStringList(evaluation.getStrengths()));
            response.setMissingConcepts(
                    readStringList(evaluation.getWeaknesses())
            );
            response.setImprovementSuggestions(
                    readStringList(feedback.path("improvementSuggestions"))
            );
            response.setSampleStrongAnswer(
                    idealAnswer.path("sampleStrongAnswer").asText()
            );
            return response;
        } catch (IOException | RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Interview evaluation could not be read."
            );
        }
    }

    private List<String> readStringList(String json) throws IOException {
        return readStringList(objectMapper.readTree(json));
    }

    private List<String> readStringList(JsonNode values) {
        List<String> result = new ArrayList<>();
        if (values == null || !values.isArray()) {
            return result;
        }
        for (JsonNode value : values) {
            if (value.isTextual()) {
                result.add(value.textValue());
            }
        }
        return result;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Interview evaluation could not be saved."
            );
        }
    }

    protected InterviewSession createPendingSession(
            StartInterviewRequest request,
            Long authenticatedUserId,
            Resume resume,
            ResumeAnalysis analysis
    ) {
        return transactionTemplate.execute(status -> {
            InterviewSession session = new InterviewSession();
            LocalDateTime now = LocalDateTime.now();

            session.setUserId(authenticatedUserId);
            session.setResumeId(resume.getId());
            session.setResumeAnalysisId(analysis.getId());
            session.setResumeAnalysisSnapshot(createSnapshot(analysis));
            session.setTargetRole(request.getTargetRole().trim());
            session.setDifficulty(request.getDifficulty());
            session.setStatus(QUESTION_GENERATION_PENDING);
            session.setCurrentQuestionNumber(1);
            session.setQuestionGenerationAttemptCount(0);
            session.setStartedAt(now);
            session.setCreatedAt(now);
            session.setUpdatedAt(now);

            return sessionRepository.save(session);
        });
    }

    protected void activateSessionWithInitialQuestion(
            Long sessionId,
            String questionText
    ) {
        transactionTemplate.executeWithoutResult(status -> {
            InterviewSession session = sessionRepository.findById(sessionId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Interview session not found."
                    ));

            if (questionRepository.findBySessionIdAndQuestionNumber(
                    sessionId, 1
            ).isPresent()) {
                if (!ACTIVE.equals(session.getStatus())) {
                    session.setStatus(ACTIVE);
                    session.setUpdatedAt(LocalDateTime.now());
                    sessionRepository.save(session);
                }
                return;
            }

            InterviewQuestion initialQuestion = new InterviewQuestion();
            initialQuestion.setSessionId(sessionId);
            initialQuestion.setQuestionNumber(1);
            initialQuestion.setQuestionText(questionText);
            initialQuestion.setQuestionType("INITIAL");
            initialQuestion.setDifficulty(session.getDifficulty());
            initialQuestion.setStatus("ACTIVE");
            initialQuestion.setCreatedAt(LocalDateTime.now());
            questionRepository.saveAndFlush(initialQuestion);

            session.setStatus(ACTIVE);
            session.setUpdatedAt(LocalDateTime.now());
            sessionRepository.save(session);
        });
    }

    protected void markGenerationFailed(Long sessionId, String ignoredError) {
        transactionTemplate.executeWithoutResult(status -> {
            InterviewSession session = sessionRepository.findById(sessionId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Interview session not found."
                    ));

            int attempts = Optional.ofNullable(
                    session.getQuestionGenerationAttemptCount()
            ).orElse(0) + 1;
            session.setStatus(QUESTION_GENERATION_FAILED);
            session.setQuestionGenerationAttemptCount(attempts);
            session.setQuestionGenerationLastError(
                    "Initial interview question generation failed."
            );
            session.setQuestionGenerationRetryAt(
                    LocalDateTime.now().plusMinutes(5)
            );
            session.setUpdatedAt(LocalDateTime.now());
            sessionRepository.save(session);
        });
    }

    private String createSnapshot(ResumeAnalysis analysis) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("candidateName", analysis.getCandidateName());
        snapshot.put("professionalSummary", analysis.getProfessionalSummary());
        snapshot.put("experienceLevel", analysis.getExperienceLevel());
        snapshot.put("resumeScore", analysis.getResumeScore());
        snapshot.put("education", analysis.getEducation());
        snapshot.put("technicalSkills", analysis.getTechnicalSkills());
        snapshot.put("projects", analysis.getProjects());
        snapshot.put("certifications", analysis.getCertifications());
        snapshot.put("strengths", analysis.getStrengths());
        snapshot.put("skillGaps", analysis.getSkillGaps());
        snapshot.put("recommendedRoles", analysis.getRecommendedRoles());

        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Resume analysis snapshot could not be created."
            );
        }
    }

    private InterviewSessionResponse toResponse(InterviewSession session) {
        InterviewSessionResponse response = new InterviewSessionResponse();
        response.setSessionId(session.getId());
        response.setResumeId(session.getResumeId());
        response.setTargetRole(session.getTargetRole());
        response.setDifficulty(session.getDifficulty());
        response.setStatus(session.getStatus());

        questionRepository.findBySessionIdAndQuestionNumber(
                session.getId(), session.getCurrentQuestionNumber()
        ).ifPresent(question -> response.setCurrentQuestion(
                toQuestionResponse(question)
        ));

        return response;
    }

    private InterviewQuestionDTO toQuestionResponse(
            InterviewQuestion question
    ) {
        InterviewQuestionDTO response = new InterviewQuestionDTO();
        response.setQuestionId(question.getId());
        response.setQuestionNumber(question.getQuestionNumber());
        response.setQuestionType(question.getQuestionType());
        response.setDifficulty(question.getDifficulty());
        response.setQuestionText(question.getQuestionText());
        response.setAnswerSubmitted(false);
        return response;
    }

    private record AnswerSubmissionContext(
            Long answerId,
            Long evaluationId,
            String resumeAnalysisSnapshot,
            String targetRole,
            String difficulty,
            String questionText,
            String answerText,
            InterviewAnswerResponse existingResponse
    ) {
    }

    private record AdaptiveQuestionContext(
            Long sessionId,
            Long evaluationId,
            Long parentQuestionId,
            Integer nextQuestionNumber,
            String resumeAnalysisSnapshot,
            String targetRole,
            String currentDifficulty,
            String nextDifficulty,
            String interviewHistory
    ) {
    }

    public static class InterviewGenerationFailedException
            extends RuntimeException {

        private final Long sessionId;

        public InterviewGenerationFailedException(Long sessionId) {
            super("Initial interview question generation failed.");
            this.sessionId = sessionId;
        }

        public Long getSessionId() {
            return sessionId;
        }
    }

    public static class AnswerEvaluationFailedException
            extends RuntimeException {

        private final Long answerId;
        private final Long evaluationId;
        private final Integer httpStatus;

        public AnswerEvaluationFailedException(
                Long answerId,
                Long evaluationId,
                Integer httpStatus
        ) {
            super("Interview answer evaluation failed.");
            this.answerId = answerId;
            this.evaluationId = evaluationId;
            this.httpStatus = httpStatus;
        }

        public Long getAnswerId() {
            return answerId;
        }

        public Long getEvaluationId() {
            return evaluationId;
        }

        public Integer getHttpStatus() {
            return httpStatus;
        }
    }

    public static class EvaluationInProgressException extends RuntimeException {

        private final Long answerId;
        private final Long evaluationId;

        public EvaluationInProgressException(
                Long answerId,
                Long evaluationId
        ) {
            super("Answer evaluation is already in progress.");
            this.answerId = answerId;
            this.evaluationId = evaluationId;
        }

        public Long getAnswerId() {
            return answerId;
        }

        public Long getEvaluationId() {
            return evaluationId;
        }
    }

    public static class NextQuestionGenerationFailedException
            extends RuntimeException {

        private final Long sessionId;
        private final Long evaluationId;

        public NextQuestionGenerationFailedException(
                Long sessionId,
                Long evaluationId
        ) {
            super("Next interview question generation failed.");
            this.sessionId = sessionId;
            this.evaluationId = evaluationId;
        }

        public Long getSessionId() {
            return sessionId;
        }

        public Long getEvaluationId() {
            return evaluationId;
        }
    }

    public static class NextQuestionGenerationInProgressException
            extends RuntimeException {

        private final Long sessionId;
        private final Long evaluationId;

        public NextQuestionGenerationInProgressException(
                Long sessionId,
                Long evaluationId
        ) {
            super("Next interview question generation is already in progress.");
            this.sessionId = sessionId;
            this.evaluationId = evaluationId;
        }

        public Long getSessionId() {
            return sessionId;
        }

        public Long getEvaluationId() {
            return evaluationId;
        }
    }

    private static class DuplicateQuestionException extends RuntimeException {
    }
}
