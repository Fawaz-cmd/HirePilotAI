package com.hirepilot.backend.interview.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "interview_evaluations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_interview_evaluation_answer",
                        columnNames = "answer_id"
                )
        },
        indexes = {
                @Index(name = "idx_interview_evaluations_status", columnList = "status"),
                @Index(name = "idx_interview_evaluations_retry", columnList = "next_retry_at")
        }
)
public class InterviewEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "answer_id", nullable = false)
    private Long answerId;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "score")
    private Double score;

    @Column(name = "technical_accuracy")
    private Double technicalAccuracy;

    @Column(name = "communication")
    private Double communication;

    @Column(name = "relevance")
    private Double relevance;

    @Lob
    @Column(name = "strengths", columnDefinition = "JSON")
    private String strengths;

    @Lob
    @Column(name = "weaknesses", columnDefinition = "JSON")
    private String weaknesses;

    @Lob
    @Column(name = "feedback", columnDefinition = "TEXT")
    private String feedback;

    @Lob
    @Column(name = "ideal_answer_points", columnDefinition = "JSON")
    private String idealAnswerPoints;

    @Column(name = "follow_up_needed")
    private Boolean followUpNeeded;

    @Column(name = "follow_up_focus")
    private String followUpFocus;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @Lob
    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public Long getAnswerId() {
        return answerId;
    }

    public void setAnswerId(Long answerId) {
        this.answerId = answerId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public Double getTechnicalAccuracy() {
        return technicalAccuracy;
    }

    public void setTechnicalAccuracy(Double technicalAccuracy) {
        this.technicalAccuracy = technicalAccuracy;
    }

    public Double getCommunication() {
        return communication;
    }

    public void setCommunication(Double communication) {
        this.communication = communication;
    }

    public Double getRelevance() {
        return relevance;
    }

    public void setRelevance(Double relevance) {
        this.relevance = relevance;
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

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public String getIdealAnswerPoints() {
        return idealAnswerPoints;
    }

    public void setIdealAnswerPoints(String idealAnswerPoints) {
        this.idealAnswerPoints = idealAnswerPoints;
    }

    public Boolean getFollowUpNeeded() {
        return followUpNeeded;
    }

    public void setFollowUpNeeded(Boolean followUpNeeded) {
        this.followUpNeeded = followUpNeeded;
    }

    public String getFollowUpFocus() {
        return followUpFocus;
    }

    public void setFollowUpFocus(String followUpFocus) {
        this.followUpFocus = followUpFocus;
    }

    public Integer getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(Integer attemptCount) {
        this.attemptCount = attemptCount;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public LocalDateTime getNextRetryAt() {
        return nextRetryAt;
    }

    public void setNextRetryAt(LocalDateTime nextRetryAt) {
        this.nextRetryAt = nextRetryAt;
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
