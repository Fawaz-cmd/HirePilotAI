package com.hirepilot.backend.interview.dto;

import java.util.List;

public class InterviewAnswerResponse {

    private Long answerId;
    private Long evaluationId;
    private String status;
    private Double score;
    private Double technicalCorrectness;
    private Double depthOfUnderstanding;
    private Double clarity;
    private Double relevance;
    private List<String> strengths;
    private List<String> missingConcepts;
    private List<String> improvementSuggestions;
    private String sampleStrongAnswer;
    private InterviewQuestionDTO nextQuestion;

    public Long getAnswerId() {
        return answerId;
    }

    public void setAnswerId(Long answerId) {
        this.answerId = answerId;
    }

    public Long getEvaluationId() {
        return evaluationId;
    }

    public void setEvaluationId(Long evaluationId) {
        this.evaluationId = evaluationId;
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

    public Double getTechnicalCorrectness() {
        return technicalCorrectness;
    }

    public void setTechnicalCorrectness(Double technicalCorrectness) {
        this.technicalCorrectness = technicalCorrectness;
    }

    public Double getDepthOfUnderstanding() {
        return depthOfUnderstanding;
    }

    public void setDepthOfUnderstanding(Double depthOfUnderstanding) {
        this.depthOfUnderstanding = depthOfUnderstanding;
    }

    public Double getClarity() {
        return clarity;
    }

    public void setClarity(Double clarity) {
        this.clarity = clarity;
    }

    public Double getRelevance() {
        return relevance;
    }

    public void setRelevance(Double relevance) {
        this.relevance = relevance;
    }

    public List<String> getStrengths() {
        return strengths;
    }

    public void setStrengths(List<String> strengths) {
        this.strengths = strengths;
    }

    public List<String> getMissingConcepts() {
        return missingConcepts;
    }

    public void setMissingConcepts(List<String> missingConcepts) {
        this.missingConcepts = missingConcepts;
    }

    public List<String> getImprovementSuggestions() {
        return improvementSuggestions;
    }

    public void setImprovementSuggestions(List<String> improvementSuggestions) {
        this.improvementSuggestions = improvementSuggestions;
    }

    public String getSampleStrongAnswer() {
        return sampleStrongAnswer;
    }

    public void setSampleStrongAnswer(String sampleStrongAnswer) {
        this.sampleStrongAnswer = sampleStrongAnswer;
    }

    public InterviewQuestionDTO getNextQuestion() {
        return nextQuestion;
    }

    public void setNextQuestion(InterviewQuestionDTO nextQuestion) {
        this.nextQuestion = nextQuestion;
    }
}
