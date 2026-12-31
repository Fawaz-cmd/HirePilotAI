package com.hirepilot.backend.interview.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InterviewAIServiceEvaluationTest {

    private static final String VALID_EVALUATION = """
            {
              "score": 7.5,
              "technicalCorrectness": 8,
              "depthOfUnderstanding": 7,
              "clarity": 8,
              "relevance": 9,
              "strengths": ["Used \\"defense in depth\\" correctly"],
              "missingConcepts": [],
              "improvementSuggestions": ["Explain the trade-off"],
              "sampleStrongAnswer": "Use a \\\\ lock and release it safely."
            }
            """;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = mock(HttpClient.class);

    @Test
    void parsesEvaluationJsonWithExpectedKeysAndTypes() throws Exception {
        respondWith(VALID_EVALUATION);

        InterviewAIService.AnswerEvaluationResult result = service()
                .evaluateAnswer(
                        "resume", "Backend Engineer", "MEDIUM",
                        "Question", "Answer"
                );

        assertEquals(7.5, result.getScore());
        assertEquals(8.0, result.getTechnicalCorrectness());
        assertEquals(7.0, result.getDepthOfUnderstanding());
        assertEquals(8.0, result.getClarity());
        assertEquals(9.0, result.getRelevance());
        assertEquals(
                "Used \"defense in depth\" correctly",
                result.getStrengths().get(0)
        );
        assertEquals("Use a \\ lock and release it safely.",
                result.getSampleStrongAnswer());
    }

    @Test
    void rejectsEvaluationMissingARequiredField() throws Exception {
        respondWith(VALID_EVALUATION.replace(
                "  \"relevance\": 9,\n", ""
        ));

        assertInvalidEvaluation();
    }

    @Test
    void rejectsEvaluationWithIncorrectFieldTypes() throws Exception {
        respondWith(VALID_EVALUATION.replace("\"score\": 7.5", "\"score\": \"7.5\""));

        assertInvalidEvaluation();
    }

    @Test
    void rejectsMalformedJsonAndTrailingContent() throws Exception {
        respondWith(VALID_EVALUATION.replace(
                "\"relevance\": 9,", "\"relevance\": 9,,"
        ));
        assertInvalidEvaluation();

        respondWith(VALID_EVALUATION + " extra");
        assertInvalidEvaluation();
    }

    private void assertInvalidEvaluation() {
        assertThrows(
                InterviewAIService.AnswerEvaluationException.class,
                () -> service().evaluateAnswer(
                        "resume", "Backend Engineer", "MEDIUM",
                        "Question", "Answer"
                )
        );
    }

    private InterviewAIService service() {
        return new InterviewAIService(
                objectMapper,
                httpClient,
                "test-api-key",
                "https://groq.test/openai/v1",
                "openai/gpt-oss-120b"
        );
    }

    private void respondWith(String content) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(
                "{\"choices\":[{\"message\":{\"content\":"
                        + objectMapper.writeValueAsString(content)
                        + "}}]}"
        );
        doReturn(response).when(httpClient).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }
}
