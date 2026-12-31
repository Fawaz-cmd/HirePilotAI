package com.hirepilot.backend.interview.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewAIServiceErrorTest {

    private final HttpClient httpClient = mock(HttpClient.class);
    private final Logger logger =
            (Logger) LoggerFactory.getLogger(InterviewAIService.class);
    private final ListAppender<ILoggingEvent> logAppender =
            new ListAppender<>();

    @BeforeEach
    void attachLogAppender() {
        logAppender.start();
        logger.addAppender(logAppender);
    }

    @AfterEach
    void detachLogAppender() {
        logger.detachAppender(logAppender);
        logAppender.stop();
    }

    @Test
    void reportsGroq400AndLogsOnlySanitizedErrorFields() throws Exception {
        String answer = "Candidate answer with private details.";
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(400);
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode error = mapper.createObjectNode();
        error.put("type", "invalid_request_error");
        error.put("code", "json_validate_failed");
        error.put(
                "message",
                "Rejected answer: " + answer
                        + " Bearer groq-secret api_key=sk-secret configured-key"
        );
        error.put(
                "failed_generation",
                "{\"answer\":\"" + answer
                        + "\",\"note\":\"Generated JSON could not be validated\"}"
        );
        ObjectNode body = mapper.createObjectNode();
        body.set("error", error);
        when(response.body()).thenReturn(body.toString());
        doReturn(response).when(httpClient).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
        InterviewAIService service = service();

        InterviewAIService.AnswerEvaluationException failure = assertThrows(
                InterviewAIService.AnswerEvaluationException.class,
                () -> service.evaluateAnswer(
                        "Candidate resume details.",
                        "Backend Engineer",
                        "MEDIUM",
                        "Explain the design.",
                        answer
                )
        );

        assertEquals(400, failure.getHttpStatus());
        String logs = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (first, next) -> first + "\n" + next);
        assertTrue(logs.contains("providerErrorStatus=400"));
        assertFalse(logs.contains("providerErrorBody="));
        assertFalse(logs.contains("rootCauseMessage="));
        assertFalse(logs.contains(answer));
        assertFalse(logs.contains("Candidate resume details."));
        assertFalse(logs.contains("groq-secret"));
        assertFalse(logs.contains("sk-secret"));
        assertFalse(logs.contains("configured-key"));
    }

    @Test
    void doesNotLogProviderErrorBody() throws Exception {
        String privateMarker = "private-provider-response";
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(400);
        when(response.body()).thenReturn(
                "{\"error\":{\"message\":\"" + privateMarker + "\"}}"
        );
        doReturn(response).when(httpClient).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        assertThrows(
                InterviewAIService.AnswerEvaluationException.class,
                () -> service().evaluateAnswer(
                        "resume",
                        "Backend Engineer",
                        "MEDIUM",
                        "question",
                        "answer"
                )
        );

        String logs = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (first, next) -> first + "\n" + next);
        assertTrue(logs.contains("providerErrorStatus=400"));
        assertFalse(logs.contains("providerErrorBody="));
        assertFalse(logs.contains(privateMarker));
    }

    @Test
    void retriesTransientServerFailureAndSucceeds() throws Exception {
        HttpResponse<String> unavailable =
                response(503, "{\"error\":{\"message\":\"busy\"}}");
        HttpResponse<String> success =
                response(200, questionResponse("Next question?"));
        doReturn(unavailable)
                .doReturn(success)
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );

        assertEquals(
                "Next question?",
                generateNextQuestion(service())
        );

        verify(httpClient, times(2)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void honorsRetryAfterForRateLimit() throws Exception {
        HttpResponse<String> rateLimited = response(
                429,
                "{\"error\":{\"message\":\"rate limited\"}}",
                "0"
        );
        HttpResponse<String> success =
                response(200, questionResponse("Next question?"));
        doReturn(rateLimited)
                .doReturn(success)
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );

        assertEquals(
                "Next question?",
                generateNextQuestion(service())
        );

        verify(httpClient, times(2)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
        assertTrue(logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("retryAfterMillis=0")));
    }

    @Test
    void doesNotRetryBeforeAnExcessiveRetryAfterDelay() throws Exception {
        doReturn(response(
                        429,
                        "{\"error\":{\"message\":\"rate limited\"}}",
                        "60"
                ))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );

        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );

        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
        assertTrue(logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("retryAfterMillis=60000")));
    }

    @Test
    void doesNotRetryPermanentProviderOrValidationFailures() throws Exception {
        HttpResponse<String> badRequest = response(
                400,
                "{\"error\":{\"type\":\"invalid_request_error\","
                        + "\"code\":\"invalid_request\","
                        + "\"message\":\"Bad request\"}}"
        );
        doReturn(badRequest).when(httpClient).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        resetHttpClient();
        doReturn(response(401, "{\"error\":{\"message\":\"unauthorized\"}}"))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        resetHttpClient();
        doReturn(response(501, "{\"error\":{\"message\":\"unsupported\"}}"))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        resetHttpClient();
        doReturn(response(200, questionResponse("")))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        resetHttpClient();
        doReturn(response(200, questionResponse(
                        "A partial question", "length"
                )))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void retriesTransportTimeoutAndConnectionFailures() throws Exception {
        HttpResponse<String> success =
                response(200, questionResponse("Next question?"));
        doThrow(new ConnectException("Connection refused"))
                .doReturn(success)
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertEquals("Next question?", generateNextQuestion(service()));
        verify(httpClient, times(2)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );

        resetHttpClient();
        doThrow(new HttpTimeoutException("request timed out"))
                .doReturn(success)
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );
        assertEquals("Next question?", generateNextQuestion(service()));
        verify(httpClient, times(2)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void stopsAfterBoundedTransientAttempts() throws Exception {
        doReturn(response(503, "{\"error\":{\"message\":\"busy\"}}"))
                .when(httpClient).send(
                        any(HttpRequest.class),
                        any(HttpResponse.BodyHandler.class)
                );

        assertThrows(
                InterviewAIService.InterviewQuestionException.class,
                () -> generateNextQuestion(service())
        );

        verify(httpClient, times(3)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    private String generateNextQuestion(InterviewAIService service) {
        return service.generateNextQuestion(
                "resume", "Backend Engineer", "MEDIUM", "HARD", "history"
        );
    }

    private String questionResponse(String question) throws Exception {
        return questionResponse(question, "stop");
    }

    private String questionResponse(
            String question,
            String finishReason
    ) throws Exception {
        return "{\"choices\":[{\"message\":{\"content\":"
                + new ObjectMapper().writeValueAsString(question)
                + "},\"finish_reason\":\"" + finishReason + "\"}]}";
    }

    private HttpResponse<String> response(int status, String body) {
        return response(status, body, null);
    }

    private HttpResponse<String> response(
            int status,
            String body,
            String retryAfter
    ) {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        HttpHeaders headers = HttpHeaders.of(
                retryAfter == null
                        ? Map.of()
                        : Map.of("Retry-After", List.of(retryAfter)),
                (name, value) -> true
        );
        when(response.headers()).thenReturn(headers);
        return response;
    }

    private void resetHttpClient() {
        org.mockito.Mockito.reset(httpClient);
    }

    private InterviewAIService service() {
        return new InterviewAIService(
                new ObjectMapper(),
                httpClient,
                "configured-key",
                "https://groq.test/openai/v1",
                "openai/gpt-oss-120b"
        );
    }
}
