package com.hirepilot.backend.careerroadmap.dto;

import java.util.List;

public record CareerRoadmapResponse(
        String targetRole,
        List<Phase> phases,
        int completionPercentage,
        int completedMilestones,
        int totalMilestones,
        String nextMilestone,
        int completedEvaluationCount,
        boolean resumeAnalysisAvailable,
        String generatedAt
) {
    public record Phase(
            String id,
            String title,
            String description,
            String priority,
            List<String> topics,
            List<Milestone> milestones
    ) {
    }

    public record Milestone(
            String id,
            String title,
            boolean completed
    ) {
    }

    public record MilestoneUpdate(boolean completed) {
    }
}
