package com.hirepilot.backend.interview.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeoutException;

@Service
public class InterviewAIService {

    private static final String DEFAULT_BASE_URL =
            "https://api.groq.com/openai/v1";
    private static final String DEFAULT_MODEL = "openai/gpt-oss-120b";
    private static final int CONNECT_TIMEOUT_SECONDS = 10;
    private static final int REQUEST_TIMEOUT_SECONDS = 60;
    private static final int INITIAL_QUESTION_MAX_OUTPUT_TOKENS = 1_024;
    private static final int EVALUATION_MAX_OUTPUT_TOKENS = 2_048;
    private static final int MAX_PROVIDER_ERROR_BODY_LENGTH = 1_000;
    private static final int MAX_FAILED_GENERATION_LENGTH = 500;
    private static final int MAX_ADAPTIVE_GENERATION_ATTEMPTS = 3;
    private static final long INITIAL_RETRY_BACKOFF_MILLIS = 250;
    private static final long MAX_RETRY_BACKOFF_MILLIS = 2_000;
    private static final long MAX_RETRY_AFTER_MILLIS = 10_000;

    private static final Logger logger =
            LoggerFactory.getLogger(InterviewAIService.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String completionsUrl;
    private final String model;

    @Autowired
    public InterviewAIService(ObjectMapper objectMapper) {
        this(
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(
                                Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS)
                        )
                        .build(),
                requiredEnvironment("GROQ_API_KEY"),
                environmentOrDefault("GROQ_BASE_URL", DEFAULT_BASE_URL),
                environmentOrDefault("GROQ_MODEL", DEFAULT_MODEL)
        );
    }

    InterviewAIService(
            ObjectMapper objectMapper,
            HttpClient httpClient,
            String apiKey,
            String baseUrl,
            String model
    ) {
        this.apiKey = apiKey;
        baseUrl = baseUrl.replaceFirst("/+$", "");
        this.completionsUrl = baseUrl + "/chat/completions";
        this.model = model;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public String generateInitialQuestion(
            String resumeAnalysisSnapshot,
            String targetRole,
            String difficulty
    ) {
        String prompt = """
                You are HirePilot AI conducting a personalized technical job interview.
                Generate exactly one initial interview question.

                Target role: %s
                Difficulty: %s

                Use only the candidate context below. The question must be relevant to
                the target role and difficulty, concise, and answerable in text.
                Return only the question, with no numbering, markdown, explanation,
                answer, or additional questions.

                Candidate resume analysis:
                --------------------
                %s
                --------------------
                """.formatted(targetRole, difficulty, resumeAnalysisSnapshot);

        try {
            return validateQuestion(callGroq(
                    prompt,
                    false,
                    INITIAL_QUESTION_MAX_OUTPUT_TOKENS,
                    resumeAnalysisSnapshot,
                    targetRole,
                    difficulty
            ));
        } catch (InterviewQuestionException exception) {
            logDiagnostic(exception);
            throw exception;
        } catch (Exception exception) {
            InterviewQuestionException failure = classifyQuestionFailure(exception);
            logDiagnostic(failure);
            throw failure;
        }
    }

    public String generateNextQuestion(
            String resumeAnalysisSnapshot,
            String targetRole,
            String currentDifficulty,
            String nextDifficulty,
            String interviewHistory
    ) {
        String prompt = """
                You are HirePilot AI conducting an adaptive technical interview.
                Generate exactly one next interview question.

                Target role: %s
                Current session difficulty: %s
                Required next-question difficulty: %s

                Use the candidate resume analysis, interview history, submitted
                answers, and prior evaluations below. Adapt the question to test
                missing concepts when the latest answer was weak, maintain the
                level for an average answer, and increase depth for a strong
                answer. Do not repeat or trivially rephrase any previous question.
                Ask exactly one concise, answerable technical question.
                Return only the question, with no numbering, markdown, explanation,
                answer, or additional questions.

                Candidate resume analysis:
                --------------------
                %s
                --------------------
                Interview history:
                --------------------
                %s
                --------------------
                """.formatted(
                targetRole,
                currentDifficulty,
                nextDifficulty,
                resumeAnalysisSnapshot,
                interviewHistory
        );

        try {
            return validateQuestion(callGroqWithTransientRetries(
                    prompt,
                    false,
                    INITIAL_QUESTION_MAX_OUTPUT_TOKENS,
                    resumeAnalysisSnapshot,
                    targetRole,
                    currentDifficulty,
                    nextDifficulty,
                    interviewHistory
            ));
        } catch (InterviewQuestionException exception) {
            logDiagnostic(exception);
            throw exception;
        } catch (Exception exception) {
            InterviewQuestionException failure =
                    classifyQuestionFailure(exception);
            logDiagnostic(failure);
            throw failure;
        }
    }

    public AnswerEvaluationResult evaluateAnswer(
            String resumeAnalysisSnapshot,
            String targetRole,
            String difficulty,
            String questionText,
            String answerText
    ) {
        String prompt = """
                You are HirePilot AI evaluating a technical interview answer.
                Return exactly one valid JSON object matching the exact schema
                below. Include every listed key and no other keys. The example
                values illustrate types; evaluate the candidate rather than
                copying the example values.

                {
                  "score": 7.5,
                  "technicalCorrectness": 8.0,
                  "depthOfUnderstanding": 7.0,
                  "clarity": 8.0,
                  "relevance": 9.0,
                  "strengths": ["A specific strength"],
                  "missingConcepts": ["A relevant missing concept"],
                  "improvementSuggestions": ["A specific suggestion"],
                  "sampleStrongAnswer": "A concise example answer."
                }

                Output requirements:
                - The five score fields must be JSON numbers from 0 to 10,
                  never quoted strings, words, NaN, or Infinity.
                - strengths, missingConcepts, and improvementSuggestions must
                  each be JSON arrays containing only non-empty JSON strings.
                  An empty array is allowed when there are no items.
                - sampleStrongAnswer must be a non-empty JSON string.
                - Include all nine fields with these exact names and types.
                  Do not use null, undefined, or any other value.
                - Escape quotation marks, backslashes, control characters, and
                  other special characters correctly inside JSON strings.
                - Use double quotes for JSON keys and strings. Do not include
                  trailing commas.
                - Return no Markdown fences, comments, explanations, or text
                  before or after the single JSON object.
                - Keep arrays concise and sampleStrongAnswer brief.

                Target role: %s
                Difficulty: %s
                Candidate resume analysis:
                --------------------
                %s
                --------------------
                Interview question:
                --------------------
                %s
                --------------------
                Candidate answer:
                --------------------
                %s
                --------------------

                Evaluate technical correctness, depth of understanding, clarity,
                and relevance to the question. Keep feedback specific.
                """.formatted(
                targetRole,
                difficulty,
                resumeAnalysisSnapshot,
                questionText,
                answerText
        );

        try {
            return parseAnswerEvaluation(callGroq(
                    prompt,
                    true,
                    EVALUATION_MAX_OUTPUT_TOKENS,
                    resumeAnalysisSnapshot,
                    targetRole,
                    difficulty,
                    questionText,
                    answerText
            ));
        } catch (AnswerEvaluationException exception) {
            logEvaluationDiagnostic(exception);
            throw exception;
        } catch (Exception exception) {
            InterviewQuestionException classified =
                    classifyQuestionFailure(exception);
            AnswerEvaluationException failure = new AnswerEvaluationException(
                    classified.getCategory(),
                    classified.getHttpStatus(),
                    classified.isTimeout(),
                    classified.getExceptionClass(),
                    "Interview answer evaluation failed.",
                    classified
            );
            logEvaluationDiagnostic(failure);
            throw failure;
        }
    }

    private String callGroq(
            String prompt,
            boolean jsonObjectResponse,
            int maxOutputTokens,
            String... sensitiveValues
    ) throws IOException, InterruptedException {
        ObjectNode request = objectMapper.createObjectNode();
        request.put("model", model);
        request.put("temperature", 0.2);
        request.put("max_tokens", maxOutputTokens > 0 ? maxOutputTokens : 256);
        request.putArray("messages")
                .addObject()
                .put("role", "user")
                .put("content", prompt);
        if (jsonObjectResponse) {
            request.putObject("response_format").put("type", "json_object");
        }

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(completionsUrl))
                .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(request)
                ))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    httpRequest, HttpResponse.BodyHandlers.ofString()
            );
        } catch (IOException exception) {
            throw new ProviderTransportException(exception);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new GroqApiException(
                    response.statusCode(),
                    sanitizedProviderErrorBody(
                            response.body(),
                            sensitiveValuesIncludingApiKey(sensitiveValues)
                    ),
                    retryAfterHeader(response)
            );
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(response.body());
        } catch (IOException exception) {
            throw new InvalidProviderResponseException(
                    "Groq returned invalid response JSON."
            );
        }
        if (root == null) {
            throw new InvalidProviderResponseException(
                    "Groq returned an empty response."
            );
        }
        JsonNode content = root.path("choices").path(0)
                .path("message").path("content");
        if (!content.isTextual()) {
            throw new InvalidProviderResponseException(
                    "Groq returned an invalid response."
            );
        }
        JsonNode finishReason = root.path("choices").path(0)
                .path("finish_reason");
        if ("length".equals(finishReason.asText())) {
            throw new InvalidProviderResponseException(
                    "Groq response reached the output token limit."
            );
        }
        return content.textValue();
    }

    private String callGroqWithTransientRetries(
            String prompt,
            boolean jsonObjectResponse,
            int maxOutputTokens,
            String... sensitiveValues
    ) throws IOException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            try {
                return callGroq(
                        prompt,
                        jsonObjectResponse,
                        maxOutputTokens,
                        sensitiveValues
                );
            } catch (IOException | RuntimeException exception) {
                Long retryAfterMillis = retryAfterMillis(exception);
                if (attempt >= MAX_ADAPTIVE_GENERATION_ATTEMPTS
                        || !isTransientProviderFailure(exception)
                        || (retryAfterMillis != null
                        && retryAfterMillis > MAX_RETRY_AFTER_MILLIS)) {
                    throw exception;
                }

                long backoff = Math.min(
                        INITIAL_RETRY_BACKOFF_MILLIS
                                * (1L << (attempt - 1)),
                        MAX_RETRY_BACKOFF_MILLIS
                );
                long jitteredBackoff = ThreadLocalRandom.current().nextLong(
                        Math.max(1, backoff / 2),
                        backoff + backoff / 2 + 1
                );
                long delayMillis = Math.max(
                        jitteredBackoff,
                        retryAfterMillis == null ? 0 : retryAfterMillis
                );
                GroqApiException apiException = groqApiExceptionIn(exception);
                logger.warn(
                        "Retrying adaptive Groq generation: attempt={}, "
                                + "maxAttempts={}, category={}, httpStatus={}, "
                                + "exceptionClass={}, delayMillis={}, "
                                + "retryAfterMillis={}",
                        attempt + 1,
                        MAX_ADAPTIVE_GENERATION_ATTEMPTS,
                        failureCategory(exception),
                        apiException == null ? null : apiException.statusCode(),
                        rootCause(exception).getClass().getName(),
                        delayMillis,
                        retryAfterMillis
                );
                Thread.sleep(delayMillis);
            }
        }
    }

    private boolean isTransientProviderFailure(Throwable failure) {
        if (isTimeoutFailure(failure)) {
            return true;
        }
        Throwable current = failure;
        while (current != null) {
            if (current instanceof ProviderTransportException) {
                return true;
            }
            if (current instanceof GroqApiException apiException) {
                return isTransientStatus(apiException.statusCode());
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean isTransientStatus(int statusCode) {
        return statusCode == 408
                || statusCode == 429
                || (statusCode >= 500 && statusCode <= 599
                && statusCode != 501 && statusCode != 505
                && statusCode != 511);
    }

    private Long retryAfterMillis(Throwable failure) {
        GroqApiException apiException = groqApiExceptionIn(failure);
        if (apiException == null || apiException.retryAfter() == null) {
            return null;
        }

        String value = apiException.retryAfter().trim();
        try {
            return Math.max(0, Math.multiplyExact(
                    Long.parseLong(value), 1_000L
            ));
        } catch (NumberFormatException | ArithmeticException ignored) {
            try {
                return Math.max(
                        0,
                        ZonedDateTime.parse(
                                value, DateTimeFormatter.RFC_1123_DATE_TIME
                        ).toInstant().toEpochMilli() - Instant.now().toEpochMilli()
                );
            } catch (RuntimeException invalidDate) {
                return null;
            }
        }
    }

    private String retryAfterHeader(HttpResponse<?> response) {
        return Optional.ofNullable(response.headers())
                .flatMap(headers -> headers.firstValue("Retry-After"))
                .orElse(null);
    }

    private GroqApiException groqApiExceptionIn(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof GroqApiException apiException) {
                return apiException;
            }
            current = current.getCause();
        }
        return null;
    }

    private FailureCategory failureCategory(Throwable failure) {
        GroqApiException apiException = groqApiExceptionIn(failure);
        if (apiException != null) {
            return classifyApiStatus(apiException.statusCode());
        }
        if (isTimeoutFailure(failure)) {
            return FailureCategory.TIMEOUT;
        }
        Throwable current = failure;
        while (current != null) {
            if (current instanceof ProviderTransportException) {
                return FailureCategory.CONNECTION_ERROR;
            }
            current = current.getCause();
        }
        return FailureCategory.UNKNOWN;
    }

    private AnswerEvaluationResult parseAnswerEvaluation(String content) {
        if (content == null || content.isBlank()) {
            throw invalidEvaluation("Groq returned an empty evaluation.");
        }

        try {
            JsonNode root = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(content);
            if (root == null || !root.isObject()) {
                throw invalidEvaluation("Groq returned an invalid evaluation.");
            }
            AnswerEvaluationResult result = new AnswerEvaluationResult();
            result.setScore(score(root, "score"));
            result.setTechnicalCorrectness(
                    score(root, "technicalCorrectness")
            );
            result.setDepthOfUnderstanding(
                    score(root, "depthOfUnderstanding")
            );
            result.setClarity(score(root, "clarity"));
            result.setRelevance(score(root, "relevance"));
            result.setStrengths(stringList(root, "strengths"));
            result.setMissingConcepts(stringList(root, "missingConcepts"));
            result.setImprovementSuggestions(
                    stringList(root, "improvementSuggestions")
            );
            result.setSampleStrongAnswer(
                    requiredText(root, "sampleStrongAnswer")
            );
            return result;
        } catch (AnswerEvaluationException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw invalidEvaluation("Groq returned an invalid evaluation.");
        }
    }

    private double score(JsonNode root, String field) {
        JsonNode value = root.get(field);
        if (value == null || !value.isNumber()
                || value.doubleValue() < 0
                || value.doubleValue() > 10) {
            throw invalidEvaluation("Groq returned an invalid evaluation.");
        }
        return value.doubleValue();
    }

    private List<String> stringList(JsonNode root, String field) {
        JsonNode values = root.get(field);
        if (values == null || !values.isArray()) {
            throw invalidEvaluation("Groq returned an invalid evaluation.");
        }

        List<String> result = new ArrayList<>();
        for (JsonNode value : values) {
            if (!value.isTextual() || value.textValue().isBlank()) {
                throw invalidEvaluation("Groq returned an invalid evaluation.");
            }
            result.add(value.textValue());
        }
        return result;
    }

    private String requiredText(JsonNode root, String field) {
        JsonNode value = root.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw invalidEvaluation("Groq returned an invalid evaluation.");
        }
        return value.textValue();
    }

    private AnswerEvaluationException invalidEvaluation(String message) {
        return new AnswerEvaluationException(
                FailureCategory.INVALID_RESPONSE,
                null,
                false,
                AnswerEvaluationException.class.getName(),
                message
        );
    }

    private String validateQuestion(String generatedQuestion) {
        if (generatedQuestion == null) {
            throw new InterviewQuestionException(
                    FailureCategory.INVALID_RESPONSE,
                    null,
                    false,
                    InterviewQuestionException.class.getName(),
                    "Groq returned an empty interview question."
            );
        }

        String question = generatedQuestion
                .replaceFirst("^```(?:text)?\\s*", "")
                .replaceFirst("\\s*```$", "")
                .trim();

        if (question.isBlank() || question.length() > 2000) {
            throw new InterviewQuestionException(
                    FailureCategory.INVALID_RESPONSE,
                    null,
                    false,
                    InterviewQuestionException.class.getName(),
                    "Groq returned an invalid interview question."
            );
        }
        return question;
    }

    private InterviewQuestionException classifyQuestionFailure(
            Throwable failure
    ) {
        Throwable cause = failure;
        while ((cause instanceof ExecutionException
                || cause instanceof CompletionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }

        if (isTimeoutFailure(cause)) {
            return new InterviewQuestionException(
                    FailureCategory.TIMEOUT,
                    null,
                    true,
                    cause.getClass().getName(),
                    "Initial interview question generation timed out.",
                    cause
            );
        }
        if (hasCause(cause, ProviderTransportException.class)) {
            return new InterviewQuestionException(
                    FailureCategory.CONNECTION_ERROR,
                    null,
                    false,
                    rootCause(cause).getClass().getName(),
                    "Groq provider connection failed.",
                    cause
            );
        }
        if (cause instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
        if (cause instanceof GroqApiException apiException) {
            return new InterviewQuestionException(
                    classifyApiStatus(apiException.statusCode),
                    apiException.statusCode,
                    false,
                    cause.getClass().getName(),
                    "Initial interview question generation failed.",
                    cause
            );
        }
        if (cause instanceof InvalidProviderResponseException) {
            return new InterviewQuestionException(
                    FailureCategory.INVALID_RESPONSE,
                    null,
                    false,
                    cause.getClass().getName(),
                    "Groq returned an invalid response.",
                    cause
            );
        }
        return new InterviewQuestionException(
                FailureCategory.API_ERROR,
                null,
                false,
                cause.getClass().getName(),
                "Initial interview question generation failed.",
                cause
        );
    }

    private boolean isTimeoutFailure(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof TimeoutException
                    || current.getClass().getName().contains("HttpTimeout")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean hasCause(
            Throwable failure,
            Class<? extends Throwable> expectedType
    ) {
        Throwable current = failure;
        while (current != null) {
            if (expectedType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private FailureCategory classifyApiStatus(int statusCode) {
        if (statusCode == 401 || statusCode == 403) {
            return FailureCategory.AUTHENTICATION;
        }
        if (statusCode == 429) {
            return FailureCategory.QUOTA;
        }
        if (statusCode == 400 || statusCode == 422) {
            return FailureCategory.INVALID_REQUEST;
        }
        if (statusCode == 404) {
            return FailureCategory.MODEL_ERROR;
        }
        if (isTransientStatus(statusCode)) {
            return FailureCategory.TRANSIENT_PROVIDER_ERROR;
        }
        return FailureCategory.API_ERROR;
    }

    private void logDiagnostic(InterviewQuestionException failure) {
        Throwable rootCause = rootCause(failure);
        GroqApiException apiException = groqApiExceptionIn(failure);
        logger.warn(
                "Groq interview generation failure: exceptionClass={}, "
                        + "category={}, httpStatus={}, timeout={}, "
                        + "requestTimeoutSeconds={}, retryAfterMillis={}, "
                        + "providerErrorStatus={}, rootCauseClass={}",
                failure.getExceptionClass(),
                failure.getCategory(),
                failure.getHttpStatus(),
                failure.isTimeout(),
                REQUEST_TIMEOUT_SECONDS,
                retryAfterMillis(failure),
                apiException == null ? null : apiException.statusCode(),
                rootCause.getClass().getName()
        );
    }

    private void logEvaluationDiagnostic(AnswerEvaluationException failure) {
        Throwable rootCause = rootCause(failure);
        GroqApiException apiException = groqApiExceptionIn(failure);
        logger.warn(
                "Groq interview answer evaluation failure: exceptionClass={}, "
                        + "category={}, httpStatus={}, timeout={}, "
                        + "requestTimeoutSeconds={}, retryAfterMillis={}, "
                        + "providerErrorStatus={}, rootCauseClass={}",
                failure.getExceptionClass(),
                failure.getCategory(),
                failure.getHttpStatus(),
                failure.isTimeout(),
                REQUEST_TIMEOUT_SECONDS,
                retryAfterMillis(failure),
                apiException == null ? null : apiException.statusCode(),
                rootCause.getClass().getName()
        );
    }

    private String sanitizedProviderErrorBody(
            String responseBody,
            String... sensitiveValues
    ) {
        if (responseBody == null || responseBody.isBlank()) {
            return "<empty>";
        }

        String diagnosticBody = responseBody;
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode error = root == null ? null : root.get("error");
            if (error != null && error.isObject()) {
                ObjectNode safeError = objectMapper.createObjectNode();
                for (String field : List.of(
                        "type", "code", "message", "failed_generation"
                )) {
                    JsonNode value = error.get(field);
                    if (value != null && value.isValueNode()) {
                        String safeValue = sanitizeErrorField(
                                value.asText(), sensitiveValues
                        );
                        if ("failed_generation".equals(field)
                                && safeValue.length()
                                > MAX_FAILED_GENERATION_LENGTH) {
                            safeValue = safeValue.substring(
                                    0, MAX_FAILED_GENERATION_LENGTH
                            ) + "...";
                        }
                        safeError.put(
                                field,
                                safeValue
                        );
                    }
                }
                diagnosticBody = objectMapper.writeValueAsString(safeError);
            } else if (error != null && error.isValueNode()) {
                ObjectNode safeError = objectMapper.createObjectNode();
                safeError.put(
                        "message",
                        sanitizeErrorField(error.asText(), sensitiveValues)
                );
                diagnosticBody = objectMapper.writeValueAsString(safeError);
            } else if (root != null && root.isObject()) {
                diagnosticBody = "{\"message\":\"Unrecognized error response.\"}";
            } else {
                diagnosticBody = sanitizeErrorField(
                        responseBody, sensitiveValues
                );
            }
        } catch (IOException exception) {
            diagnosticBody = sanitizeErrorField(
                    responseBody, sensitiveValues
            );
        }

        return diagnosticBody.length() > MAX_PROVIDER_ERROR_BODY_LENGTH
                ? diagnosticBody.substring(
                        0, MAX_PROVIDER_ERROR_BODY_LENGTH
                ) + "..."
                : diagnosticBody;
    }

    private String[] sensitiveValuesIncludingApiKey(
            String... sensitiveValues
    ) {
        String[] values = new String[sensitiveValues.length + 1];
        values[0] = apiKey;
        System.arraycopy(
                sensitiveValues, 0, values, 1, sensitiveValues.length
        );
        return values;
    }

    private String sanitizeErrorField(
            String value,
            String... sensitiveValues
    ) {
        String sanitized = value.replaceAll("\\s+", " ").trim();
        for (String sensitiveValue : sensitiveValues) {
            if (sensitiveValue == null || sensitiveValue.isBlank()) {
                continue;
            }
            String normalizedSensitiveValue =
                    sensitiveValue.replaceAll("\\s+", " ").trim();
            if (sanitized.contains(sensitiveValue)
                    || sanitized.contains(normalizedSensitiveValue)) {
                sanitized = sanitized.replace(
                        sensitiveValue, "[REDACTED]"
                ).replace(normalizedSensitiveValue, "[REDACTED]");
            }
        }
        return sanitized
                .replaceAll(
                        "(?i)(authorization\\s*[:=]\\s*bearer\\s+)[^\\s,;]+",
                        "$1[REDACTED]"
                )
                .replaceAll(
                        "(?i)(bearer\\s+)[A-Za-z0-9._~+/-]+=*",
                        "$1[REDACTED]"
                )
                .replaceAll(
                        "(?i)((?:api[_-]?key|password|token)\\s*[:=]\\s*)"
                                + "[^\\s,;]+",
                        "$1[REDACTED]"
                )
                .replaceAll(
                        "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}",
                        "[REDACTED_EMAIL]"
                );
    }

    private Throwable rootCause(Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is not configured.");
        }
        return value;
    }

    private static String environmentOrDefault(
            String name,
            String defaultValue
    ) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private enum FailureCategory {
        TIMEOUT,
        AUTHENTICATION,
        QUOTA,
        INVALID_REQUEST,
        TRANSIENT_PROVIDER_ERROR,
        CONNECTION_ERROR,
        API_ERROR,
        MODEL_ERROR,
        INVALID_RESPONSE,
        UNKNOWN
    }

    private static class GroqApiException extends IOException {
        private final int statusCode;
        private final String responseBody;
        private final String retryAfter;

        private GroqApiException(
                int statusCode,
                String responseBody,
                String retryAfter
        ) {
            super("Groq returned HTTP " + statusCode + ".");
            this.statusCode = statusCode;
            this.responseBody = responseBody;
            this.retryAfter = retryAfter;
        }

        private int statusCode() {
            return statusCode;
        }

        private String responseBody() {
            return responseBody;
        }

        private String retryAfter() {
            return retryAfter;
        }
    }

    private static class ProviderTransportException extends IOException {
        private ProviderTransportException(IOException cause) {
            super(cause.getMessage(), cause);
        }
    }

    private static class InvalidProviderResponseException extends IOException {
        private InvalidProviderResponseException(String message) {
            super(message);
        }
    }

    public static class InterviewQuestionException extends RuntimeException {
        private final FailureCategory category;
        private final Integer httpStatus;
        private final boolean timeout;
        private final String exceptionClass;

        public InterviewQuestionException(
                FailureCategory category,
                Integer httpStatus,
                boolean timeout,
                String exceptionClass,
                String message
        ) {
            super(message);
            this.category = category;
            this.httpStatus = httpStatus;
            this.timeout = timeout;
            this.exceptionClass = exceptionClass;
        }

        public InterviewQuestionException(
                FailureCategory category,
                Integer httpStatus,
                boolean timeout,
                String exceptionClass,
                String message,
                Throwable cause
        ) {
            super(message, cause);
            this.category = category;
            this.httpStatus = httpStatus;
            this.timeout = timeout;
            this.exceptionClass = exceptionClass;
        }

        public FailureCategory getCategory() {
            return category;
        }

        public Integer getHttpStatus() {
            return httpStatus;
        }

        public boolean isTimeout() {
            return timeout;
        }

        public String getExceptionClass() {
            return exceptionClass;
        }
    }

    public static class AnswerEvaluationException extends RuntimeException {
        private final FailureCategory category;
        private final Integer httpStatus;
        private final boolean timeout;
        private final String exceptionClass;

        public AnswerEvaluationException(
                FailureCategory category,
                Integer httpStatus,
                boolean timeout,
                String exceptionClass,
                String message
        ) {
            super(message);
            this.category = category;
            this.httpStatus = httpStatus;
            this.timeout = timeout;
            this.exceptionClass = exceptionClass;
        }

        public AnswerEvaluationException(
                FailureCategory category,
                Integer httpStatus,
                boolean timeout,
                String exceptionClass,
                String message,
                Throwable cause
        ) {
            super(message, cause);
            this.category = category;
            this.httpStatus = httpStatus;
            this.timeout = timeout;
            this.exceptionClass = exceptionClass;
        }

        public FailureCategory getCategory() {
            return category;
        }

        public Integer getHttpStatus() {
            return httpStatus;
        }

        public boolean isTimeout() {
            return timeout;
        }

        public String getExceptionClass() {
            return exceptionClass;
        }
    }

    public static class AnswerEvaluationResult {
        private Double score;
        private Double technicalCorrectness;
        private Double depthOfUnderstanding;
        private Double clarity;
        private Double relevance;
        private List<String> strengths;
        private List<String> missingConcepts;
        private List<String> improvementSuggestions;
        private String sampleStrongAnswer;

        public Double getScore() {
            return score;
        }

        public void setScore(Double score) {
            this.score = score;
        }

        public Double getTechnicalCorrectness() {
            return technicalCorrectness;
        }

        public void setTechnicalCorrectness(Double technicalCorrectness) {
            this.technicalCorrectness = technicalCorrectness;
        }

        public Double getDepthOfUnderstanding() {
            return depthOfUnderstanding;
        }

        public void setDepthOfUnderstanding(Double depthOfUnderstanding) {
            this.depthOfUnderstanding = depthOfUnderstanding;
        }

        public Double getClarity() {
            return clarity;
        }

        public void setClarity(Double clarity) {
            this.clarity = clarity;
        }

        public Double getRelevance() {
            return relevance;
        }

        public void setRelevance(Double relevance) {
            this.relevance = relevance;
        }

        public List<String> getStrengths() {
            return strengths;
        }

        public void setStrengths(List<String> strengths) {
            this.strengths = strengths;
        }

        public List<String> getMissingConcepts() {
            return missingConcepts;
        }

        public void setMissingConcepts(List<String> missingConcepts) {
            this.missingConcepts = missingConcepts;
        }

        public List<String> getImprovementSuggestions() {
            return improvementSuggestions;
        }

        public void setImprovementSuggestions(
                List<String> improvementSuggestions
        ) {
            this.improvementSuggestions = improvementSuggestions;
        }

        public String getSampleStrongAnswer() {
            return sampleStrongAnswer;
        }

        public void setSampleStrongAnswer(String sampleStrongAnswer) {
            this.sampleStrongAnswer = sampleStrongAnswer;
        }
    }
}
