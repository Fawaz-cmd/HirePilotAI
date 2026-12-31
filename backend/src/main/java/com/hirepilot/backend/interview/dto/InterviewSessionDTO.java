package com.hirepilot.backend.interview.dto;

public class InterviewSessionDTO {

    private Long sessionId;
    private Long resumeId;
    private String targetRole;
    private String difficulty;
    private String status;
    private InterviewQuestionDTO currentQuestion;

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Long getResumeId() {
        return resumeId;
    }

    public void setResumeId(Long resumeId) {
        this.resumeId = resumeId;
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

    public InterviewQuestionDTO getCurrentQuestion() {
        return currentQuestion;
    }

    public void setCurrentQuestion(InterviewQuestionDTO currentQuestion) {
        this.currentQuestion = currentQuestion;
    }
}
