package com.hirepilot.backend.preparation.service;

import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.entity.PreparationProgress;
import com.hirepilot.backend.preparation.repository.PreparationProgressRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PreparationHubServiceTest {

    private final SkillGapAnalysisService skillGapAnalysisService =
            mock(SkillGapAnalysisService.class);
    private final PreparationProgressRepository progressRepository =
            mock(PreparationProgressRepository.class);
    private final PreparationHubService service = new PreparationHubService(
            skillGapAnalysisService,
            progressRepository
    );

    @Test
    void consolidatesRelatedSuggestionsAndPreservesMappableProgress() {
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(analysis(List.of(
                        gap(
                                "Collections",
                                "Critical",
                                "Java collections",
                                "HashMap performance",
                                "Hashtable behavior"
                        ),
                        gap(
                                "Concurrency",
                                "High",
                                "ConcurrentHashMap thread safety",
                                "Synchronization"
                        ),
                        gap(
                                "Interview feedback",
                                "Medium",
                                "This concept was tested in an interview; "
                                        + "explaining it supports interview readiness."
                        )
                )));
        when(progressRepository.findByUserId(7L))
                .thenReturn(List.of(progress(
                        7L, "HashMap performance", true
                )));

        PreparationHubResponse result = service.getHub(7L);

        assertEquals(2, result.totalTopics());
        assertEquals(1, result.completedTopics());
        assertEquals(50, result.completionPercentage());
        PreparationHubResponse.Topic collections = topic(
                result, "Java Collections Framework"
        );
        assertEquals("Critical", collections.priority());
        assertTrue(collections.completed());
        assertEquals(2, collections.resources().size());
        assertTrue(collections.description().contains("hashing behavior"));
        assertFalse(collections.description().toLowerCase()
                .contains("interview"));

        PreparationHubResponse.Topic concurrency = topic(
                result, "Multithreading and Concurrency"
        );
        assertEquals("High", concurrency.priority());
        assertFalse(concurrency.completed());
        assertEquals(2, concurrency.resources().size());
        assertFalse(result.topics().stream()
                .anyMatch(item -> item.name().equals("HashMap performance")));
        verify(progressRepository).findByUserId(7L);
    }

    @Test
    void emitsOnlyRelevantCatalogTopicsWithDistinctCuratedResources() {
        List<SkillGap> gaps = List.of(
                gap("Java fundamentals and object-oriented programming", "High"),
                gap("Java Collections", "High"),
                gap("Exception handling", "High"),
                gap("Multithreading and thread safety", "High"),
                gap("JDBC database connectivity", "High"),
                gap("Spring dependency injection", "High"),
                gap("Spring Boot fundamentals", "High"),
                gap("REST API development", "High"),
                gap("Spring Data JPA and Hibernate", "High"),
                gap("Transaction management", "High"),
                gap("MySQL SQL joins", "High"),
                gap("Database design and normalization", "High"),
                gap("HTML CSS responsive design", "High"),
                gap("JavaScript React", "High"),
                gap("JUnit integration testing", "High")
        );
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(analysis(gaps));
        when(progressRepository.findByUserId(7L)).thenReturn(List.of());

        PreparationHubResponse result = service.getHub(7L);

        assertEquals(15, result.totalTopics());
        assertEquals(15, result.topics().stream()
                .map(PreparationHubResponse.Topic::id)
                .distinct()
                .count());
        List<String> resourceUrls = result.topics().stream()
                .flatMap(item -> item.resources().stream())
                .map(PreparationHubResponse.Resource::url)
                .toList();
        assertTrue(result.topics().stream().allMatch(item ->
                item.resources().size() >= 2
                        && item.resources().size() <= 3
                        && !item.description().toLowerCase()
                                .contains("interview")
        ));
        assertEquals(resourceUrls.size(), resourceUrls.stream()
                .distinct()
                .count());
        assertFalse(resourceUrls.stream().anyMatch(url ->
                url.contains("cs50") || url.contains("ocw.mit.edu")
        ));
        assertTrue(topic(result, "SQL Queries and MySQL Fundamentals")
                .resources().stream()
                .anyMatch(resource -> resource.url().contains("sqlbolt.com")));
        assertTrue(topic(result, "Spring Boot Fundamentals")
                .resources().stream()
                .allMatch(resource -> resource.url().contains("spring.io")
                        || resource.url().contains("spring-boot")));
    }

    @Test
    void canonicalPendingStateOverridesLegacyCompletion() {
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(analysis(List.of(
                        gap("Java Collections", "High")
                )));
        when(progressRepository.findByUserId(7L))
                .thenReturn(List.of(
                        progress(7L, "HashMap performance", true),
                        progress(7L, "Java Collections Framework", false)
                ));

        PreparationHubResponse result = service.getHub(7L);

        assertFalse(topic(result, "Java Collections Framework").completed());
    }

    @Test
    void completionUpdateUsesTheConsolidatedTopicAndAuthenticatedUser() {
        when(skillGapAnalysisService.analyze(7L))
                .thenReturn(analysis(List.of(
                        gap("Java Collections", "High")
                )));
        when(progressRepository.findByUserIdAndTopicName(
                7L, "Java Collections Framework"
        )).thenReturn(Optional.empty());

        AtomicReference<PreparationProgress> saved = new AtomicReference<>();
        when(progressRepository.save(any(PreparationProgress.class)))
                .thenAnswer(invocation -> {
                    PreparationProgress progress = invocation.getArgument(0);
                    saved.set(progress);
                    return progress;
                });
        when(progressRepository.findByUserId(7L))
                .thenAnswer(invocation -> saved.get() == null
                        ? List.of()
                        : List.of(saved.get()));

        PreparationHubResponse result = service.setTopicCompleted(
                7L, "Java Collections Framework", true
        );

        assertEquals(7L, saved.get().getUserId());
        assertEquals("Java Collections Framework", saved.get().getTopicName());
        assertTrue(saved.get().getCompleted());
        assertEquals(1, result.completedTopics());
        assertEquals(100, result.completionPercentage());
        verify(progressRepository).save(saved.get());
    }

    @Test
    void loadsProgressOnlyForTheRequestedUser() {
        when(skillGapAnalysisService.analyze(8L))
                .thenReturn(analysis(List.of(
                        gap("Java Collections", "High")
                )));
        when(progressRepository.findByUserId(8L))
                .thenReturn(List.of(progress(
                        8L, "Java Collections Framework", true
                )));

        PreparationHubResponse result = service.getHub(8L);

        assertTrue(topic(result, "Java Collections Framework").completed());
        verify(progressRepository).findByUserId(8L);
        verify(progressRepository, never()).findByUserId(7L);
        verify(skillGapAnalysisService).analyze(8L);
    }

    private PreparationHubResponse.Topic topic(
            PreparationHubResponse response,
            String name
    ) {
        return response.topics().stream()
                .filter(item -> item.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private SkillGap gap(String name, String priority, String... topics) {
        return new SkillGap(
                name,
                "INTERVIEW_EVALUATION",
                priority,
                50,
                name,
                "Improving this area supports the selected role.",
                List.of(topics),
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }

    private SkillGapAnalysisResponse analysis(List<SkillGap> gaps) {
        return new SkillGapAnalysisResponse(
                "Full Stack Java Developer", 55, 1, 1, List.of(), List.of(),
                gaps, "", "2026-01-01"
        );
    }

    private PreparationProgress progress(
            Long userId,
            String topicName,
            boolean completed
    ) {
        PreparationProgress progress = new PreparationProgress();
        progress.setUserId(userId);
        progress.setTopicName(topicName);
        progress.setCompleted(completed);
        progress.setUpdatedAt(LocalDateTime.now());
        return progress;
    }
}
