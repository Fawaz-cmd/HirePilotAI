package com.hirepilot.backend.resume.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class ResumeTextExtractor {

    public String extractText(Path filePath, String fileType)
            throws IOException {

        if (filePath == null || !Files.exists(filePath)) {
            throw new IOException(
                    "Resume file not found: " + filePath
            );
        }

        if ("PDF".equalsIgnoreCase(fileType)) {
            return extractPdfText(filePath);
        }

        if ("DOCX".equalsIgnoreCase(fileType)) {
            return extractDocxText(filePath);
        }

        throw new IllegalArgumentException(
                "Unsupported resume format: " + fileType
        );
    }


    private String extractPdfText(Path filePath)
            throws IOException {

        try (PDDocument document =
                     Loader.loadPDF(filePath.toFile())) {

            PDFTextStripper stripper =
                    new PDFTextStripper();

            return stripper.getText(document).trim();
        }
    }


    private String extractDocxText(Path filePath)
            throws IOException {

        try (
                InputStream inputStream =
                        Files.newInputStream(filePath);

                XWPFDocument document =
                        new XWPFDocument(inputStream);

                XWPFWordExtractor extractor =
                        new XWPFWordExtractor(document)
        ) {

            return extractor.getText().trim();
        }
    }
}