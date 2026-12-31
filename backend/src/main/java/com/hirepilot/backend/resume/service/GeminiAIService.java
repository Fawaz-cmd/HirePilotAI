package com.hirepilot.backend.resume.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import com.hirepilot.backend.resume.dto.ResumeAnalysisResponse;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class GeminiAIService {

    private final Client client;
    private final ObjectMapper objectMapper;

    public GeminiAIService(ObjectMapper objectMapper) {

        String apiKey = System.getenv("GEMINI_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "GEMINI_API_KEY environment variable is not configured."
            );
        }

        this.client = Client.builder()
                .apiKey(apiKey)
                .build();

        this.objectMapper = objectMapper;
    }

    public ResumeAnalysisResponse analyzeResume(String resumeText) {

        Schema stringArray =
                Schema.builder()
                        .type(Type.Known.ARRAY)
                        .items(
                                Schema.builder()
                                        .type(Type.Known.STRING)
                                        .build()
                        )
                        .build();

        Map<String, Schema> properties =
                new LinkedHashMap<>();

        properties.put(
                "candidateName",
                Schema.builder()
                        .type(Type.Known.STRING)
                        .build()
        );

        properties.put(
                "professionalSummary",
                Schema.builder()
                        .type(Type.Known.STRING)
                        .build()
        );

        properties.put(
                "experienceLevel",
                Schema.builder()
                        .type(Type.Known.STRING)
                        .build()
        );

        properties.put(
                "resumeScore",
                Schema.builder()
                        .type(Type.Known.INTEGER)
                        .build()
        );

        properties.put("education", stringArray);
        properties.put("technicalSkills", stringArray);
        properties.put("projects", stringArray);
        properties.put("certifications", stringArray);
        properties.put("strengths", stringArray);
        properties.put("skillGaps", stringArray);
        properties.put("recommendedRoles", stringArray);

        Schema schema =
                Schema.builder()
                        .type(Type.Known.OBJECT)
                        .properties(properties)
                        .required(
                                "candidateName",
                                "professionalSummary",
                                "experienceLevel",
                                "resumeScore",
                                "education",
                                "technicalSkills",
                                "projects",
                                "certifications",
                                "strengths",
                                "skillGaps",
                                "recommendedRoles"
                        )
                        .build();

        GenerateContentConfig config =
                GenerateContentConfig.builder()
                        .responseMimeType("application/json")
                        .responseSchema(schema)
                        .build();

        String prompt = """
                You are HirePilot AI, an AI-powered career readiness assistant.

                Analyze the candidate resume provided below.

                IMPORTANT RULES:

                1. Extract information from the resume accurately.
                2. Do NOT invent education, companies, experience, projects,
                   certifications, technologies, or achievements.
                3. If something is not present in the resume, return an empty
                   array or an appropriate value.
                4. Skill gaps should be realistic weaknesses or missing skills
                   relevant to the candidate's likely software career path.
                5. Resume score must be an integer from 0 to 100.
                6. Recommended roles should be realistic entry-level roles
                   based on the actual resume.
                7. Keep each array item concise.
                8. Return ONLY valid JSON matching the requested schema.
                9. Do not use Markdown.
                10. Do not add explanations outside the JSON.

                RESUME:
                --------------------
                %s
                --------------------
                """.formatted(resumeText);

        GenerateContentResponse response =
                client.models.generateContent(
                        "gemini-3.8-flash",
                        prompt,
                        config
                );

        try {

            return objectMapper.readValue(
                    response.text(),
                    ResumeAnalysisResponse.class
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Failed to parse Gemini resume analysis.",
                    e
            );
        }
    }
}