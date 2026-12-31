package com.hirepilot.backend.interview.controller;

import com.hirepilot.backend.interview.dto.InterviewSessionResponse;
import com.hirepilot.backend.interview.dto.StartInterviewRequest;
import com.hirepilot.backend.interview.dto.SubmitInterviewAnswerRequest;
import com.hirepilot.backend.interview.service.InterviewService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    @PostMapping
    public ResponseEntity<?> startInterview(
            @Valid @RequestBody StartInterviewRequest request,
            HttpSession session
    ) {
        Long authenticatedUserId = authenticatedUserId(session);
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(interviewService.startInterview(
                            request, authenticatedUserId
                    ));
        } catch (InterviewService.InterviewGenerationFailedException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "sessionId", exception.getSessionId(),
                            "status", "QUESTION_GENERATION_FAILED",
                            "message",
                            "Initial interview question generation failed."
                    ));
        }
    }

    @GetMapping("/{sessionId}")
    public InterviewSessionResponse getInterview(
            @PathVariable Long sessionId,
            HttpSession session
    ) {
        return interviewService.getSession(
                sessionId, authenticatedUserId(session)
        );
    }

    @PostMapping("/{sessionId}/questions/{questionId}/answers")
    public ResponseEntity<?> submitAnswer(
            @PathVariable Long sessionId,
            @PathVariable Long questionId,
            @Valid @RequestBody SubmitInterviewAnswerRequest request,
            HttpSession session
    ) {
        Long authenticatedUserId = authenticatedUserId(session);
        try {
            return ResponseEntity.ok(
                    interviewService.submitAnswer(
                            sessionId, questionId, request,
                            authenticatedUserId
                    )
            );
        } catch (InterviewService.AnswerEvaluationFailedException exception) {
            return ResponseEntity.status(evaluationFailureStatus(
                    exception.getHttpStatus()
            ))
                    .body(Map.of(
                            "answerId", exception.getAnswerId(),
                            "evaluationId", exception.getEvaluationId(),
                            "status", "EVALUATION_FAILED",
                            "message",
                            "Answer was saved, but evaluation failed. "
                                    + "Please retry evaluation."
                    ));
        } catch (InterviewService.NextQuestionGenerationFailedException
                 exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "sessionId", exception.getSessionId(),
                            "evaluationId", exception.getEvaluationId(),
                            "status", "NEXT_QUESTION_GENERATION_FAILED",
                            "message",
                            "Answer and evaluation were saved, but the next "
                                    + "question could not be generated. "
                                    + "Retry the same request safely."
                    ));
        } catch (InterviewService.NextQuestionGenerationInProgressException
                 exception) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(Map.of(
                            "sessionId", exception.getSessionId(),
                            "evaluationId", exception.getEvaluationId(),
                            "status", "NEXT_QUESTION_GENERATION_IN_PROGRESS",
                            "message",
                            "Answer and evaluation were saved; the next "
                                    + "question is already being generated."
                    ));
        } catch (InterviewService.EvaluationInProgressException exception) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(Map.of(
                                    "answerId", exception.getAnswerId(),
                                    "evaluationId", exception.getEvaluationId(),
                                    "status", "EVALUATION_IN_PROGRESS",
                                    "message",
                                    "Answer evaluation is already in progress."
                    ));
        }
    }

    private HttpStatus evaluationFailureStatus(Integer providerStatus) {
        HttpStatus status = providerStatus == null
                ? null
                : HttpStatus.resolve(providerStatus);
        return status != null && status.is4xxClientError()
                ? status
                : HttpStatus.SERVICE_UNAVAILABLE;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatusException(
            ResponseStatusException exception
    ) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("message", exception.getReason()));
    }

    private Long authenticatedUserId(HttpSession session) {
        Object value = session == null
                ? null
                : session.getAttribute("authenticatedUserId");
        if (!(value instanceof Long userId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to continue."
            );
        }
        return userId;
    }
}
