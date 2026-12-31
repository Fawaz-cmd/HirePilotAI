package com.hirepilot.backend.resume.service;

import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
public class ResumeTextCleaner {

    /*
     * Removes characters that commonly appear as
     * extraction artifacts from PDF files.
     */
    private static final Pattern CONTROL_CHARACTERS =
            Pattern.compile("[\\p{Cntrl}&&[^\r\n\t]]");

    /*
     * Converts multiple spaces into a single space.
     */
    private static final Pattern MULTIPLE_SPACES =
            Pattern.compile("[ ]{2,}");

    /*
     * Converts excessive blank lines into at most
     * two line breaks.
     */
    private static final Pattern EXCESSIVE_NEWLINES =
            Pattern.compile("\\n{3,}");

    /*
     * Removes repeated bullet characters that can be
     * created by PDF layout extraction.
     */
    private static final Pattern REPEATED_BULLETS =
            Pattern.compile("(?m)^[•·▪●○◦\\-]{1,}\\s*$");

    public String clean(String text) {

        if (text == null || text.isBlank()) {
            return "";
        }

        String cleaned = text;

        // Remove invisible/control characters
        cleaned = CONTROL_CHARACTERS
                .matcher(cleaned)
                .replaceAll("");

        // Normalize Windows line endings
        cleaned = cleaned.replace("\r\n", "\n");
        cleaned = cleaned.replace("\r", "\n");

        // Remove repeated bullet-only lines
        cleaned = REPEATED_BULLETS
                .matcher(cleaned)
                .replaceAll("");

        // Remove excessive spaces
        cleaned = MULTIPLE_SPACES
                .matcher(cleaned)
                .replaceAll(" ");

        // Remove excessive blank lines
        cleaned = EXCESSIVE_NEWLINES
                .matcher(cleaned)
                .replaceAll("\n\n");

        // Remove spaces around line breaks
        cleaned = cleaned.replaceAll(
                " *\n *",
                "\n"
        );

        return cleaned.trim();
    }
}