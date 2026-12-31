package com.hirepilot.backend;

import com.google.genai.Client;

public class GeminiTest {

    public static void main(String[] args) {

        String apiKey = System.getenv("GEMINI_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("❌ GEMINI_API_KEY not found.");
            return;
        }

        System.out.println("✅ API key found.");

        try (Client client = Client.builder()
                .apiKey(apiKey)
                .build()) {

            client.models.generateContent(
                    "gemini-3.8-flash",
                    "Say exactly: HirePilot AI Gemini connection successful!",
                    null
            );

            System.out.println("Gemini connection successful.");

        } catch (Exception e) {
            System.err.println(
                    "Gemini connection failed ("
                            + e.getClass().getSimpleName() + ")."
            );
        }
    }
}