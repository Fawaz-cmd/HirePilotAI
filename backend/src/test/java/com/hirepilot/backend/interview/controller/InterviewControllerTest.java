package com.hirepilot.backend.interview.controller;

import com.hirepilot.backend.interview.dto.SubmitInterviewAnswerRequest;
import com.hirepilot.backend.interview.dto.StartInterviewRequest;
import com.hirepilot.backend.interview.service.InterviewService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InterviewControllerTest {

    @Test
    void preservesGroqBadRequestStatusAndRetryIdentifiers() {
        InterviewService interviewService = mock(InterviewService.class);
        InterviewController controller =
                new InterviewController(interviewService);
        when(interviewService.submitAnswer(
                eq(8L), eq(7L), any(SubmitInterviewAnswerRequest.class),
                eq(7L)
        )).thenThrow(new InterviewService.AnswerEvaluationFailedException(
                6L, 6L, 400
        ));

        ResponseEntity<?> response = controller.submitAnswer(
                8L, 7L, request(), authenticatedSession()
        );

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertEquals(6L, body.get("answerId"));
        assertEquals(6L, body.get("evaluationId"));
        assertEquals("EVALUATION_FAILED", body.get("status"));
    }

    @Test
    void keepsUnavailableStatusWhenProviderStatusIsMissing() {
        InterviewService interviewService = mock(InterviewService.class);
        InterviewController controller =
                new InterviewController(interviewService);
        when(interviewService.submitAnswer(
                eq(8L), eq(7L), any(SubmitInterviewAnswerRequest.class),
                eq(7L)
        )).thenThrow(new InterviewService.AnswerEvaluationFailedException(
                6L, 6L, null
        ));

        ResponseEntity<?> response = controller.submitAnswer(
                8L, 7L, request(), authenticatedSession()
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode()
        );
    }

    @Test
    void unauthenticatedInterviewRequestsAreRejectedBeforeServiceCalls() {
        InterviewService interviewService = mock(InterviewService.class);
        InterviewController controller =
                new InterviewController(interviewService);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getInterview(8L, null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void unauthenticatedInterviewApiRequestsReturn401() throws Exception {
        InterviewService interviewService = mock(InterviewService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                new InterviewController(interviewService)
        ).build();

        mockMvc.perform(get("/api/interviews/8"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/interviews")
                        .contentType("application/json")
                        .content("{\"userId\":12,\"resumeId\":3,"
                                + "\"targetRole\":\"Developer\","
                                + "\"difficulty\":\"MEDIUM\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(
                        "/api/interviews/8/questions/7/answers"
                )
                        .contentType("application/json")
                        .content("{\"userId\":12,"
                                + "\"answerText\":\"Candidate answer\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void interviewUsesSessionUserInsteadOfRequestUserId() {
        InterviewService interviewService = mock(InterviewService.class);
        InterviewController controller =
                new InterviewController(interviewService);
        StartInterviewRequest request = new StartInterviewRequest();
        request.setUserId(12L);
        request.setResumeId(3L);
        request.setTargetRole("Developer");
        request.setDifficulty("MEDIUM");

        controller.startInterview(request, authenticatedSession());

        verify(interviewService).startInterview(request, 7L);
    }

    private SubmitInterviewAnswerRequest request() {
        SubmitInterviewAnswerRequest request =
                new SubmitInterviewAnswerRequest();
        request.setUserId(12L);
        request.setAnswerText("Candidate answer");
        return request;
    }

    private MockHttpSession authenticatedSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", 7L);
        return session;
    }
}
