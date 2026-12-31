package com.hirepilot.backend.resume.service;

import com.hirepilot.backend.resume.dto.UploadResumeResponse;
import com.hirepilot.backend.resume.entity.Resume;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * ResumeService — all business logic for resume uploads.
 *
 * Responsibilities:
 * 1. Validate file type (PDF / DOCX only)
 * 2. Validate file size (max 5 MB)
 * 3. Generate a unique stored filename for each upload
 * 4. Save the file to the server uploads directory
 * 5. Save resume metadata to MySQL via the repository
 */
@Service
public class ResumeService {

    private final JpaRepository<Resume, Long> resumeRepository;

    // Read from application.properties: hirepilot.upload.dir=uploads
    @Value("${hirepilot.upload.dir:uploads}")
    private String uploadDir;

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".docx");
    private static final byte[] PDF_SIGNATURE =
            "%PDF-".getBytes(StandardCharsets.US_ASCII);

    public ResumeService(JpaRepository<Resume, Long> resumeRepository) {
        this.resumeRepository = resumeRepository;
    }

    /**
     * Main upload method called by the controller.
     *
     * @param file   the MultipartFile received from the request
     * @param userId the logged-in user's ID
     * @return UploadResumeResponse with metadata
     */
    public UploadResumeResponse uploadResume(MultipartFile file, Long userId) throws IOException {

        // ── 1. Basic validation ────────────────────────────────
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a file to upload.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size exceeds the 5 MB limit.");
        }

        // ── 2. Validate file type by content-type AND extension ──
        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null) {
            throw new IllegalArgumentException("File name is missing.");
        }

        String extension = getExtension(originalFilename)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "Only PDF and DOCX files are allowed."
            );
        }

        byte[] contents = file.getBytes();
        if (contents.length > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "File size exceeds the 5 MB limit."
            );
        }
        validateFileContents(extension, contents);

        // ── 3. Create the upload directory if it doesn't exist ──
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(uploadPath);

        // ── 4. Generate a unique stored filename ────────────────
        String storedFilename = UUID.randomUUID() + extension;
        Path targetPath = uploadPath.resolve(storedFilename).normalize();
        if (!targetPath.startsWith(uploadPath)) {
            throw new IOException("Invalid upload destination.");
        }

        // ── 5. Save the file to the server ──────────────────────
        Files.write(
                targetPath,
                contents,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE
        );

        // ── 6. Build the entity and save to MySQL ───────────────
        Resume resume = new Resume();
        resume.setUserId(userId);
        resume.setOriginalFilename(originalFilename);
        resume.setStoredFilename(storedFilename);
        resume.setFilePath(targetPath.toString());
        resume.setFileType(extension.replace(".", "").toUpperCase()); // "PDF" or "DOCX"
        resume.setFileSize((long) contents.length);
        resume.setUploadTimestamp(LocalDateTime.now());
        resume.setProcessingStatus("UPLOADED");

        Resume saved = resumeRepository.save(resume);

        // ── 7. Return a clean response ──────────────────────────
        return new UploadResumeResponse(
                saved.getId(),
                saved.getUserId(),
                saved.getOriginalFilename(),
                saved.getFileType(),
                saved.getFileSize(),
                saved.getProcessingStatus(),
                "Resume uploaded successfully."
        );
    }

    /**
     * Extracts the file extension including the dot, e.g. "resume.pdf" → ".pdf".
     * Returns "" if no extension is found.
     */
    private String getExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        return lastDot >= 0 ? filename.substring(lastDot) : "";
    }

    private void validateFileContents(String extension, byte[] contents) {
        if (".pdf".equals(extension)) {
            if (!startsWith(contents, PDF_SIGNATURE)) {
                throw new IllegalArgumentException(
                        "The selected file is not a valid PDF."
                );
            }
            return;
        }

        try (XWPFDocument document =
                     new XWPFDocument(new ByteArrayInputStream(contents))) {
            if (document.getDocument() == null) {
                throw new IllegalArgumentException(
                        "The selected DOCX file is invalid."
                );
            }
        } catch (IOException | RuntimeException exception) {
            throw new IllegalArgumentException(
                    "The selected DOCX file is invalid.",
                    exception
            );
        }
    }

    private boolean startsWith(byte[] contents, byte[] signature) {
        if (contents.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (contents[index] != signature[index]) {
                return false;
            }
        }
        return true;
    }
}
