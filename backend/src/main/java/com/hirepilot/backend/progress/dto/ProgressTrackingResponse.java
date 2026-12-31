package com.hirepilot.backend.progress.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ProgressTrackingResponse(
        Integer overallProgressPercentage,
        int contributingMeasures,
        ResumeProgress resume,
        InterviewProgress interview,
        SkillGapProgress skillGap,
        RoadmapProgress roadmap,
        PreparationModuleProgress preparation,
        List<RecentActivity> recentActivities
) {
    public record ResumeProgress(
            boolean resumeUploaded,
            boolean analysisCompleted,
            ResumeInfo latestUploadedResume,
            ResumeInfo latestAnalyzedResume
    ) {
    }

    public record ResumeInfo(
            String fileName,
            String processingStatus,
            Integer readinessScore,
            LocalDateTime uploadedAt,
            LocalDateTime analyzedAt
    ) {
    }

    public record InterviewProgress(
            int completedSessions,
            int totalSessions,
            int evaluatedAnswers,
            Double averageEvaluationScore,
            List<InterviewPerformance> recentPerformance
    ) {
    }

    public record InterviewPerformance(
            String targetRole,
            Double score,
            LocalDateTime completedAt
    ) {
    }

    public record SkillGapProgress(
            Integer readinessScore,
            List<String> identifiedSkills,
            List<String> strongSkills,
            List<ImprovementArea> improvementAreas
    ) {
    }

    public record ImprovementArea(String name, String priority) {
    }

    public record RoadmapProgress(
            int completedMilestones,
            int totalMilestones,
            Integer completionPercentage,
            String nextMilestone
    ) {
    }

    public record PreparationModuleProgress(
            int completedTopics,
            int totalTopics,
            int remainingTopics,
            Integer completionPercentage
    ) {
    }

    public record RecentActivity(
            String type,
            String title,
            String detail,
            LocalDateTime occurredAt
    ) {
    }
}
