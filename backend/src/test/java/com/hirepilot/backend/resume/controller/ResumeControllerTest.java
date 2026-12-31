package com.hirepilot.backend.resume.controller;

import com.hirepilot.backend.resume.dto.UploadResumeResponse;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.resume.service.GeminiAIService;
import com.hirepilot.backend.resume.service.ResumeAnalysisService;
import com.hirepilot.backend.resume.service.ResumeService;
import com.hirepilot.backend.resume.service.ResumeTextCleaner;
import com.hirepilot.backend.resume.service.ResumeTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ResumeControllerTest {

    private final ResumeService resumeService = mock(ResumeService.class);
    private final ResumeRepository resumeRepository =
            mock(ResumeRepository.class);
    private final ResumeTextExtractor resumeTextExtractor =
            mock(ResumeTextExtractor.class);
    private final ResumeTextCleaner resumeTextCleaner =
            mock(ResumeTextCleaner.class);
    private final GeminiAIService geminiAIService =
            mock(GeminiAIService.class);
    private final ResumeAnalysisService resumeAnalysisService =
            mock(ResumeAnalysisService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ResumeController controller = new ResumeController(
                resumeService,
                resumeRepository,
                resumeTextExtractor,
                resumeTextCleaner,
                geminiAIService,
                resumeAnalysisService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void everyResumeEndpointRejectsUnauthenticatedRequests() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", new byte[]{1}
        );

        mockMvc.perform(get("/api/resumes/user/7/latest"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/resumes/upload").file(file))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/resumes/17/text"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/resumes/17/analyze"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(
                resumeService,
                resumeRepository,
                resumeTextExtractor,
                geminiAIService,
                resumeAnalysisService
        );
    }

    @Test
    void uploadUsesAuthenticatedUserInsteadOfSubmittedUserId()
            throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", new byte[]{1}
        );

        mockMvc.perform(multipart("/api/resumes/upload")
                        .file(file)
                        .param("userId", "99")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isOk());

        verify(resumeService).uploadResume(any(MultipartFile.class), eq(7L));
    }

    @Test
    void latestResumeCannotBeSelectedByAnotherUsersId() throws Exception {
        mockMvc.perform(get("/api/resumes/user/99/latest")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isNotFound());

        verifyNoInteractions(resumeRepository);
    }

    @Test
    void resumeTextAndAnalysisAreScopedToAuthenticatedOwner()
            throws Exception {
        mockMvc.perform(get("/api/resumes/17/text")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/resumes/17/analyze")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isNotFound());

        verify(resumeRepository, org.mockito.Mockito.times(2))
                .findByIdAndUserId(17L, 7L);
        verify(resumeTextExtractor, never())
                .extractText(any(), any());
        verifyNoInteractions(geminiAIService, resumeAnalysisService);
    }

    @Test
    void legitimateOwnerCanReadTheirLatestResumeAndText() throws Exception {
        Resume resume = new Resume(
                7L,
                "resume.pdf",
                "resume.pdf",
                "C:\\uploads\\resume.pdf",
                "PDF",
                1L,
                null,
                "UPLOADED"
        );
        resume.setId(17L);
        when(resumeRepository.findByUserIdOrderByUploadTimestampDesc(7L))
                .thenReturn(List.of(resume));
        when(resumeRepository.findByIdAndUserId(17L, 7L))
                .thenReturn(Optional.of(resume));
        when(resumeTextExtractor.extractText(any(), eq("PDF")))
                .thenReturn("resume text");
        when(resumeTextCleaner.clean("resume text"))
                .thenReturn("clean resume text");

        mockMvc.perform(get("/api/resumes/user/7/latest")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumeId").value(17));
        mockMvc.perform(get("/api/resumes/17/text")
                        .session(authenticatedSession(7L)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "clean resume text"
                )));

        verify(resumeRepository)
                .findByUserIdOrderByUploadTimestampDesc(7L);
        verify(resumeRepository).findByIdAndUserId(17L, 7L);
    }

    private MockHttpSession authenticatedSession(Long userId) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("authenticatedUserId", userId);
        return session;
    }
}
