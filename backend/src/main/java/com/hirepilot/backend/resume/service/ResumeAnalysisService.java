package com.hirepilot.backend.resume.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.resume.dto.ResumeAnalysisDTO;
import com.hirepilot.backend.resume.dto.ResumeAnalysisResponse;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import org.springframework.stereotype.Service;
import com.hirepilot.backend.resume.dto.ResumeAnalysisDTO;
import java.time.LocalDateTime;

@Service
public class ResumeAnalysisService {

    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final ObjectMapper objectMapper;

    public ResumeAnalysisService(
            ResumeAnalysisRepository resumeAnalysisRepository,
            ObjectMapper objectMapper
    ) {
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.objectMapper = objectMapper;
    }

    public ResumeAnalysis saveAnalysis(
            Long resumeId,
            ResumeAnalysisResponse analysis
    ) {

        try {

            ResumeAnalysis resumeAnalysis =
                    resumeAnalysisRepository
                            .findByResumeId(resumeId)
                            .orElseGet(ResumeAnalysis::new);

            resumeAnalysis.setResumeId(resumeId);

            resumeAnalysis.setCandidateName(
                    analysis.getCandidateName()
            );

            resumeAnalysis.setProfessionalSummary(
                    analysis.getProfessionalSummary()
            );

            resumeAnalysis.setExperienceLevel(
                    analysis.getExperienceLevel()
            );

            resumeAnalysis.setResumeScore(
                    analysis.getResumeScore()
            );

            resumeAnalysis.setEducation(
                    objectMapper.writeValueAsString(
                            analysis.getEducation()
                    )
            );

            resumeAnalysis.setTechnicalSkills(
                    objectMapper.writeValueAsString(
                            analysis.getTechnicalSkills()
                    )
            );

            resumeAnalysis.setProjects(
                    objectMapper.writeValueAsString(
                            analysis.getProjects()
                    )
            );

            resumeAnalysis.setCertifications(
                    objectMapper.writeValueAsString(
                            analysis.getCertifications()
                    )
            );

            resumeAnalysis.setStrengths(
                    objectMapper.writeValueAsString(
                            analysis.getStrengths()
                    )
            );

            resumeAnalysis.setSkillGaps(
                    objectMapper.writeValueAsString(
                            analysis.getSkillGaps()
                    )
            );

            resumeAnalysis.setRecommendedRoles(
                    objectMapper.writeValueAsString(
                            analysis.getRecommendedRoles()
                    )
            );

            LocalDateTime now = LocalDateTime.now();

            if (resumeAnalysis.getCreatedAt() == null) {
                resumeAnalysis.setCreatedAt(now);
            }

            resumeAnalysis.setUpdatedAt(now);

            return resumeAnalysisRepository.save(
                    resumeAnalysis
            );

        } catch (JsonProcessingException e) {

            throw new RuntimeException(
                    "Failed to convert resume analysis to JSON.",
                    e
            );
        }
    }

    public ResumeAnalysis getAnalysis(Long resumeId) {

        return resumeAnalysisRepository
                .findByResumeId(resumeId)
                .orElse(null);
    }
    public ResumeAnalysisDTO toDTO(
        ResumeAnalysis analysis
) {

    try {

        ResumeAnalysisDTO dto =
                new ResumeAnalysisDTO();

        dto.setId(analysis.getId());

        dto.setResumeId(
                analysis.getResumeId()
        );

        dto.setCandidateName(
                analysis.getCandidateName()
        );

        dto.setProfessionalSummary(
                analysis.getProfessionalSummary()
        );

        dto.setExperienceLevel(
                analysis.getExperienceLevel()
        );

        dto.setResumeScore(
                analysis.getResumeScore()
        );

        dto.setEducation(
                objectMapper.readValue(
                        analysis.getEducation(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setTechnicalSkills(
                objectMapper.readValue(
                        analysis.getTechnicalSkills(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setProjects(
                objectMapper.readValue(
                        analysis.getProjects(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setCertifications(
                objectMapper.readValue(
                        analysis.getCertifications(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setStrengths(
                objectMapper.readValue(
                        analysis.getStrengths(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setSkillGaps(
                objectMapper.readValue(
                        analysis.getSkillGaps(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        dto.setRecommendedRoles(
                objectMapper.readValue(
                        analysis.getRecommendedRoles(),
                        objectMapper.getTypeFactory()
                                .constructCollectionType(
                                        java.util.List.class,
                                        String.class
                                )
                )
        );

        if (analysis.getCreatedAt() != null) {
            dto.setCreatedAt(
                    analysis.getCreatedAt().toString()
            );
        }

        if (analysis.getUpdatedAt() != null) {
            dto.setUpdatedAt(
                    analysis.getUpdatedAt().toString()
            );
        }

        return dto;

    } catch (JsonProcessingException e) {

        throw new RuntimeException(
                "Failed to convert stored analysis to response.",
                e
        );
    }
}
}