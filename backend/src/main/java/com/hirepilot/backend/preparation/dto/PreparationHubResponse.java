package com.hirepilot.backend.preparation.dto;

import java.util.List;

public record PreparationHubResponse(
        List<Topic> topics,
        int totalTopics,
        int completedTopics,
        int completionPercentage
) {
    public record Topic(
            String id,
            String name,
            String description,
            String priority,
            boolean completed,
            List<Resource> resources
    ) {
    }

    public record Resource(String title, String url) {
    }

    public record TopicCompletionRequest(
            String topicName,
            Boolean completed
    ) {
    }
}
