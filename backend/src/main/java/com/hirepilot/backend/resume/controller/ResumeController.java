package com.hirepilot.backend.resume.controller;

import com.hirepilot.backend.resume.dto.ResumeAnalysisResponse;
import com.hirepilot.backend.resume.dto.UploadResumeResponse;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.resume.service.GeminiAIService;
import com.hirepilot.backend.resume.service.ResumeAnalysisService;
import com.hirepilot.backend.resume.service.ResumeService;
import com.hirepilot.backend.resume.service.ResumeTextCleaner;
import com.hirepilot.backend.resume.service.ResumeTextExtractor;
import com.hirepilot.backend.resume.dto.ResumeAnalysisDTO;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * ResumeController — exposes the REST API for resume operations.
 *
 * Endpoints:
 * POST /api/resumes/upload
 * GET  /api/resumes/user/{userId}/latest
 * GET  /api/resumes/{id}/text
 * GET  /api/resumes/{id}/analyze
 *
 */
@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeRepository resumeRepository;
    private final ResumeTextExtractor resumeTextExtractor;
    private final ResumeTextCleaner resumeTextCleaner;
    private final GeminiAIService geminiAIService;
    private final ResumeAnalysisService resumeAnalysisService;
    public ResumeController(
            ResumeService resumeService,
            ResumeRepository resumeRepository,
            ResumeTextExtractor resumeTextExtractor,
            ResumeTextCleaner resumeTextCleaner,
            GeminiAIService geminiAIService,
            ResumeAnalysisService resumeAnalysisService
    ) {
        this.resumeService = resumeService;
        this.resumeRepository = resumeRepository;
        this.resumeTextExtractor = resumeTextExtractor;
        this.resumeTextCleaner = resumeTextCleaner;
        this.geminiAIService = geminiAIService;
        this.resumeAnalysisService = resumeAnalysisService;
    }
   

    /**
     * GET /api/resumes/user/{userId}/latest
     *
     * Returns the latest resume metadata for the authenticated user.
     */
    @GetMapping("/user/{userId}/latest")
    public ResponseEntity<?> getLatestResume(
            @PathVariable Long userId,
            HttpSession session
    ) {
        Long authenticatedUserId = authenticatedUserId(session);
        if (!authenticatedUserId.equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Resume not found."
            );
        }

        return resumeRepository
                .findByUserIdOrderByUploadTimestampDesc(authenticatedUserId)
                .stream()
                .findFirst()
                .map(resume -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("resumeId", resume.getId());
                    response.put(
                            "originalFilename",
                            resume.getOriginalFilename()
                    );
                    response.put(
                            "uploadTimestamp",
                            resume.getUploadTimestamp()
                    );
                    response.put(
                            "processingStatus",
                            resume.getProcessingStatus()
                    );
                    return ResponseEntity.ok(response);
                })
                .orElseGet(() -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put(
                            "message",
                            "No resume found for this user."
                    );
                    return ResponseEntity
                            .status(HttpStatus.NOT_FOUND)
                            .body(response);
                });
    }

    /**
     * POST /api/resumes/upload
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadResume(
            @RequestParam("file") MultipartFile file,
            HttpSession session
    ) {
        Long authenticatedUserId = authenticatedUserId(session);

        try {

            UploadResumeResponse response =
                    resumeService.uploadResume(
                            file,
                            authenticatedUserId
                    );

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {

            Map<String, String> error =
                    new HashMap<>();

            error.put(
                    "error",
                    e.getMessage()
            );

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(error);

        } catch (IOException e) {

            Map<String, String> error =
                    new HashMap<>();

            error.put(
                    "error",
                    "Failed to store the file on the server."
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error);
        }
    }

    /**
     * GET /api/resumes/{id}/text
     *
     * Extracts and cleans text from an already uploaded resume.
     */
    @GetMapping("/{id}/text")
    public ResponseEntity<?> extractResumeText(
            @PathVariable Long id,
            HttpSession session
    ) {
        Long authenticatedUserId = authenticatedUserId(session);
        Resume resume = findOwnedResume(id, authenticatedUserId);

        try {
            Path filePath =
                    Paths.get(
                            resume.getFilePath()
                    );

            String extractedText =
                    resumeTextExtractor.extractText(
                            filePath,
                            resume.getFileType()
                    );

            String cleanedText =
                    resumeTextCleaner.clean(
                            extractedText
                    );

            Map<String, Object> response =
                    new HashMap<>();

            response.put(
                    "resumeId",
                    resume.getId()
            );

            response.put(
                    "filename",
                    resume.getOriginalFilename()
            );

            response.put(
                    "fileType",
                    resume.getFileType()
            );

            response.put(
                    "text",
                    cleanedText
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {

            Map<String, String> error =
                    new HashMap<>();

            error.put(
                    "error",
                    e.getMessage()
            );

            return ResponseEntity
                    .status(
                            HttpStatus.INTERNAL_SERVER_ERROR
                    )
                    .body(error);
        }
    }

    /**
     * GET /api/resumes/{id}/analyze
     *
     * Extracts the resume text, cleans it,
     * sends it to Gemini AI, and returns the AI analysis.
     */@GetMapping("/{id}/analyze")
public ResponseEntity<?> analyzeResume(
         @PathVariable Long id,
         HttpSession session
) {
     Long authenticatedUserId = authenticatedUserId(session);
     Resume resume = findOwnedResume(id, authenticatedUserId);

    try {
        /*
         * STEP 1:
         * Check whether this resume has already
         * been analyzed and saved in MySQL.
         */
        ResumeAnalysis existingAnalysis =
                resumeAnalysisService.getAnalysis(id);

        if (existingAnalysis != null) {

            Map<String, Object> response =
                    new HashMap<>();

            response.put(
                    "resumeId",
                    resume.getId()
            );

            response.put(
                    "filename",
                    resume.getOriginalFilename()
            );

           ResumeAnalysisDTO existingAnalysisDTO =
        resumeAnalysisService.toDTO(
                existingAnalysis
        );

response.put(
        "analysis",
        existingAnalysisDTO
);

            response.put(
                    "source",
                    "database"
            );

            return ResponseEntity.ok(response);
        }

        /*
         * STEP 2:
         * No saved analysis exists.
         * Extract and clean the resume text.
         */
        Path filePath =
                Paths.get(
                        resume.getFilePath()
                );

        String extractedText =
                resumeTextExtractor.extractText(
                        filePath,
                        resume.getFileType()
                );

        String cleanedText =
                resumeTextCleaner.clean(
                        extractedText
                );

        /*
         * STEP 3:
         * Send the resume to Gemini.
         */
        ResumeAnalysisResponse analysis =
                geminiAIService.analyzeResume(
                        cleanedText
                );

        /*
         * STEP 4:
         * Save the AI analysis in MySQL.
         */
        ResumeAnalysis savedAnalysis =
                resumeAnalysisService.saveAnalysis(
                        id,
                        analysis
                );

        /*
         * STEP 5:
         * Return the saved analysis.
         */
        Map<String, Object> response =
                new HashMap<>();

        response.put(
                "resumeId",
                resume.getId()
        );

        response.put(
                "filename",
                resume.getOriginalFilename()
        );
ResumeAnalysisDTO savedAnalysisDTO =
        resumeAnalysisService.toDTO(
                savedAnalysis
        );

response.put(
        "analysis",
        savedAnalysisDTO
);

        response.put(
                "source",
                "gemini"
        );

        return ResponseEntity.ok(response);

    } catch (Exception e) {

        Map<String, String> error =
                new HashMap<>();

        error.put(
                "error",
                e.getMessage()
        );

        return ResponseEntity
                .status(
                        HttpStatus.INTERNAL_SERVER_ERROR
                )
                .body(error);
    }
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

    private Resume findOwnedResume(Long resumeId, Long userId) {
        return resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resume not found."
                ));
    }
}
