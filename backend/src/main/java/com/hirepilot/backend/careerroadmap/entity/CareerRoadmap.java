package com.hirepilot.backend.careerroadmap.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "career_roadmaps",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_career_roadmaps_user_id",
                columnNames = "user_id"
        )
)
public class CareerRoadmap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "target_role", nullable = false)
    private String targetRole;

    @Column(name = "roadmap_data", nullable = false, columnDefinition = "JSON")
    private String roadmapData;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Column(name = "completed_evaluation_count", nullable = false)
    private Integer completedEvaluationCount = 0;

    @Column(name = "resume_analysis_available", nullable = false)
    private Boolean resumeAnalysisAvailable = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public String getRoadmapData() {
        return roadmapData;
    }

    public void setRoadmapData(String roadmapData) {
        this.roadmapData = roadmapData;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public Integer getCompletedEvaluationCount() {
        return completedEvaluationCount;
    }

    public void setCompletedEvaluationCount(
            Integer completedEvaluationCount
    ) {
        this.completedEvaluationCount = completedEvaluationCount;
    }

    public Boolean getResumeAnalysisAvailable() {
        return resumeAnalysisAvailable;
    }

    public void setResumeAnalysisAvailable(
            Boolean resumeAnalysisAvailable
    ) {
        this.resumeAnalysisAvailable = resumeAnalysisAvailable;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
