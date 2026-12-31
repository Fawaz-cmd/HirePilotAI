package com.hirepilot.backend.interview.dto;

public class InterviewQuestionDTO {

    private Long questionId;
    private Integer questionNumber;
    private String questionType;
    private String difficulty;
    private String questionText;
    private boolean answerSubmitted;

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Integer getQuestionNumber() {
        return questionNumber;
    }

    public void setQuestionNumber(Integer questionNumber) {
        this.questionNumber = questionNumber;
    }

    public String getQuestionType() {
        return questionType;
    }

    public void setQuestionType(String questionType) {
        this.questionType = questionType;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public String getQuestionText() {
        return questionText;
    }

    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }

    public boolean isAnswerSubmitted() {
        return answerSubmitted;
    }

    public void setAnswerSubmitted(boolean answerSubmitted) {
        this.answerSubmitted = answerSubmitted;
    }
}
