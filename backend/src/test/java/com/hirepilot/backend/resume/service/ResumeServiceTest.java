package com.hirepilot.backend.resume.service;

import com.hirepilot.backend.resume.entity.Resume;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeServiceTest {

    private final JpaRepository<Resume, Long> resumeRepository =
            mock(JpaRepository.class);

    @TempDir
    Path tempDir;

    private ResumeService resumeService;

    @BeforeEach
    void setUp() {
        resumeService = new ResumeService(resumeRepository);
        ReflectionTestUtils.setField(
                resumeService,
                "uploadDir",
                tempDir.resolve("uploads").toString()
        );
        when(resumeRepository.save(any(Resume.class)))
                .thenAnswer(invocation -> {
                    Resume resume = invocation.getArgument(0);
                    resume.setId(21L);
                    return resume;
                });
    }

    @Test
    void acceptsPdfBySignatureEvenWhenBrowserMimeTypeIsGeneric()
            throws Exception {
        var response = resumeService.uploadResume(
                upload("resume.pdf", "application/octet-stream", validPdf()),
                7L
        );

        assertEquals(21L, response.getId());
        assertEquals("PDF", response.getFileType());
        assertStoredFilenameIsSafe(".pdf");
    }

    @Test
    void acceptsValidDocxByItsOfficePackageStructure() throws Exception {
        var response = resumeService.uploadResume(
                upload(
                        "resume.docx",
                        "application/octet-stream",
                        validDocx()
                ),
                7L
        );

        assertEquals(21L, response.getId());
        assertEquals("DOCX", response.getFileType());
        assertStoredFilenameIsSafe(".docx");
    }

    @Test
    void rejectsPdfWithAnInvalidSignature() {
        assertThrows(
                IllegalArgumentException.class,
                () -> resumeService.uploadResume(
                        upload(
                                "resume.pdf",
                                "application/pdf",
                                "not a pdf".getBytes(StandardCharsets.UTF_8)
                        ),
                        7L
                )
        );

        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    void rejectsContentThatDoesNotMatchTheFileExtension() throws Exception {
        assertThrows(
                IllegalArgumentException.class,
                () -> resumeService.uploadResume(
                        upload("resume.docx", "application/pdf", validPdf()),
                        7L
                )
        );

        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    void rejectsOversizedFilesBeforeWritingOrSaving() {
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resumeService.uploadResume(
                        upload("resume.pdf", "application/pdf", oversized),
                        7L
                )
        );

        assertEquals(
                "File size exceeds the 5 MB limit.",
                exception.getMessage()
        );
        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    void rejectsMalformedDocxPackages() throws Exception {
        assertThrows(
                IllegalArgumentException.class,
                () -> resumeService.uploadResume(
                        upload(
                                "resume.docx",
                                "application/zip",
                                malformedDocx()
                        ),
                        7L
                )
        );

        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    void ignoresUntrustedFilenameWhenChoosingStoredPath() throws Exception {
        resumeService.uploadResume(
                upload(
                        "..\\..\\outside.pdf",
                        "application/pdf",
                        validPdf()
                ),
                7L
        );

        assertStoredFilenameIsSafe(".pdf");
    }

    private MockMultipartFile upload(
            String filename,
            String contentType,
            byte[] content
    ) {
        return new MockMultipartFile(
                "file",
                filename,
                contentType,
                content
        );
    }

    private byte[] validPdf() throws IOException {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] validDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("Resume contents");
            document.write(output);
            return output.toByteArray();
        }
    }

    private byte[] malformedDocx() throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            return output.toByteArray();
        }
    }

    private void assertStoredFilenameIsSafe(String extension)
            throws IOException {
        var captor = org.mockito.ArgumentCaptor.forClass(Resume.class);
        verify(resumeRepository).save(captor.capture());
        Resume saved = captor.getValue();
        String storedFilename = saved.getStoredFilename();
        assertTrue(storedFilename.endsWith(extension));
        assertFalse(storedFilename.contains("\\"));
        assertFalse(storedFilename.contains("/"));
        UUID.fromString(
                storedFilename.substring(
                        0,
                        storedFilename.length() - extension.length()
                )
        );

        Path uploadRoot = tempDir.resolve("uploads").toAbsolutePath().normalize();
        Path storedPath = Path.of(saved.getFilePath()).normalize();
        assertTrue(storedPath.startsWith(uploadRoot));
        assertTrue(Files.exists(storedPath));
    }
}
