package com.hirepilot.backend.interview.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_sessions",
        indexes = {
                @Index(name = "idx_interview_sessions_user_id", columnList = "user_id"),
                @Index(name = "idx_interview_sessions_resume_id", columnList = "resume_id"),
                @Index(name = "idx_interview_sessions_status", columnList = "status")
        }
)
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "resume_id", nullable = false)
    private Long resumeId;

    @Column(name = "resume_analysis_id")
    private Long resumeAnalysisId;

    @Lob
    @Column(name = "resume_analysis_snapshot", nullable = false, columnDefinition = "LONGTEXT")
    private String resumeAnalysisSnapshot;

    @Column(name = "target_role", nullable = false)
    private String targetRole;

    @Column(name = "difficulty", nullable = false)
    private String difficulty;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "current_question_number", nullable = false)
    private Integer currentQuestionNumber = 1;

    @Column(name = "question_generation_attempt_count", nullable = false)
    private Integer questionGenerationAttemptCount = 0;

    @Lob
    @Column(name = "question_generation_last_error", columnDefinition = "TEXT")
    private String questionGenerationLastError;

    @Column(name = "question_generation_retry_at")
    private LocalDateTime questionGenerationRetryAt;

    @Column(name = "overall_score")
    private Double overallScore;

    @Lob
    @Column(name = "strengths", columnDefinition = "JSON")
    private String strengths;

    @Lob
    @Column(name = "weaknesses", columnDefinition = "JSON")
    private String weaknesses;

    @Lob
    @Column(name = "recommendations", columnDefinition = "JSON")
    private String recommendations;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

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

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
    }

    public Long getResumeAnalysisId() {
        return resumeAnalysisId;
    }

    public void setResumeAnalysisId(Long resumeAnalysisId) {
        this.resumeAnalysisId = resumeAnalysisId;
    }

    public String getResumeAnalysisSnapshot() {
        return resumeAnalysisSnapshot;
    }

    public void setResumeAnalysisSnapshot(String resumeAnalysisSnapshot) {
        this.resumeAnalysisSnapshot = resumeAnalysisSnapshot;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getCurrentQuestionNumber() {
        return currentQuestionNumber;
    }

    public void setCurrentQuestionNumber(Integer currentQuestionNumber) {
        this.currentQuestionNumber = currentQuestionNumber;
    }

    public Integer getQuestionGenerationAttemptCount() {
        return questionGenerationAttemptCount;
    }

    public void setQuestionGenerationAttemptCount(Integer questionGenerationAttemptCount) {
        this.questionGenerationAttemptCount = questionGenerationAttemptCount;
    }

    public String getQuestionGenerationLastError() {
        return questionGenerationLastError;
    }

    public void setQuestionGenerationLastError(String questionGenerationLastError) {
        this.questionGenerationLastError = questionGenerationLastError;
    }

    public LocalDateTime getQuestionGenerationRetryAt() {
        return questionGenerationRetryAt;
    }

    public void setQuestionGenerationRetryAt(LocalDateTime questionGenerationRetryAt) {
        this.questionGenerationRetryAt = questionGenerationRetryAt;
    }

    public Double getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(Double overallScore) {
        this.overallScore = overallScore;
    }

    public String getStrengths() {
        return strengths;
    }

    public void setStrengths(String strengths) {
        this.strengths = strengths;
    }

    public String getWeaknesses() {
        return weaknesses;
    }

    public void setWeaknesses(String weaknesses) {
        this.weaknesses = weaknesses;
    }

    public String getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(String recommendations) {
        this.recommendations = recommendations;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
