package com.hirepilot.backend.resume.dto;

/**
 * Response DTO returned after a successful upload.
 * Keeps the API response clean — we never expose the server
 * file path to the client.
 */
public class UploadResumeResponse {

    private Long id;
    private Long userId;
    private String originalFilename;
    private String fileType;
    private Long fileSize;
    private String processingStatus;
    private String message;

    public UploadResumeResponse(Long id, Long userId, String originalFilename,
                                String fileType, Long fileSize,
                                String processingStatus, String message) {
        this.id = id;
        this.userId = userId;
        this.originalFilename = originalFilename;
        this.fileType = fileType;
        this.fileSize = fileSize;
        this.processingStatus = processingStatus;
        this.message = message;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getOriginalFilename() { return originalFilename; }
    public String getFileType() { return fileType; }
    public Long getFileSize() { return fileSize; }
    public String getProcessingStatus() { return processingStatus; }
    public String getMessage() { return message; }
}
