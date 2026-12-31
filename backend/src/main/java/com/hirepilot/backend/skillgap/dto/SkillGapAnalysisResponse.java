package com.hirepilot.backend.skillgap.dto;

import java.util.List;

public record SkillGapAnalysisResponse(
        String targetRole,
        Integer readinessScore,
        int completedInterviewCount,
        int completedEvaluationCount,
        List<SkillEvidence> identifiedSkills,
        List<StrengthEvidence> strongSkills,
        List<SkillGap> skillsRequiringImprovement,
        String evidenceNotice,
        String analyzedAt
) {
    public record SkillEvidence(
            String name,
            boolean resumeMentioned,
            Integer interviewScore,
            String evidence,
            List<String> interviewStrengths,
            List<String> interviewWeaknesses
    ) {
    }

    public record StrengthEvidence(String name, String source) {
    }

    public record SkillGap(
            String name,
            String source,
            String priority,
            Integer interviewScore,
            String conceptMeaning,
            String whyItMatters,
            List<String> topicsToLearn,
            List<String> practicalExercises,
            List<String> learningSequence,
            List<String> interviewEvidence,
            String referenceAnswer
    ) {
    }
}
