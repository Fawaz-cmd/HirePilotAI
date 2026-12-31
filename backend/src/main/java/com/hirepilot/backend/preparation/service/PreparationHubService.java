package com.hirepilot.backend.preparation.service;

import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.dto.PreparationHubResponse.Resource;
import com.hirepilot.backend.preparation.dto.PreparationHubResponse.Topic;
import com.hirepilot.backend.preparation.entity.PreparationProgress;
import com.hirepilot.backend.preparation.repository.PreparationProgressRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class PreparationHubService {

    private static final List<TopicDefinition> TOPIC_CATALOG = List.of(
            topic(
                    "java-core",
                    "Core Java and Object-Oriented Programming",
                    "Build a foundation in classes, objects, inheritance, "
                            + "interfaces and clear object-oriented design.",
                    List.of(
                            "core java", "java fundamentals", "fundamentals of java",
                            "java basics", "object oriented", "oop", "inheritance",
                            "polymorphism", "encapsulation", "abstraction",
                            "class and object", "classes and objects",
                            "method overloading", "method overriding"
                    ),
                    resource("Java Object-Oriented Programming",
                            "https://dev.java/learn/language/oop/"),
                    resource("Dev.java Java Language Fundamentals",
                                    "https://dev.java/learn/language/")
            ),
            topic(
                    "java-collections",
                    "Java Collections Framework",
                    "Choose and use lists, sets and maps effectively, including "
                            + "hashing behavior and collection trade-offs.",
                    List.of(
                            "collection", "collections", "collection framework",
                            "java collections", "hashmap", "hash map", "hashtable",
                            "hash table", "concurrenthashmap", "concurrent hash map",
                            "arraylist", "linkedlist", "hashset", "treemap",
                            "collection interface", "collection performance"
                    ),
                    resource("Dev.java Collections and Streams",
                            "https://dev.java/learn/api/collections-and-streams/"),
                    resource("Oracle Java Collections Tutorial",
                            "https://docs.oracle.com/javase/tutorial/collections/")
            ),
            topic(
                    "java-exceptions",
                    "Exception Handling in Java",
                    "Handle failures with checked and unchecked exceptions, "
                            + "meaningful propagation and appropriate custom exceptions.",
                    List.of(
                            "exception", "exceptions", "exception handling",
                            "checked exception", "unchecked exception",
                            "try catch", "custom exception", "throw and throws"
                    ),
                    resource("Dev.java Exceptions Guide",
                            "https://dev.java/learn/language/annotations-exceptions/"),
                    resource("Oracle Exceptions Tutorial",
                            "https://docs.oracle.com/javase/tutorial/essential/exceptions/")
            ),
            topic(
                    "java-concurrency",
                    "Multithreading and Concurrency",
                    "Reason about shared state, synchronization, thread safety "
                            + "and common executor-based concurrency patterns.",
                    List.of(
                            "thread", "threads", "multithreading", "concurrency",
                            "concurrent", "synchronization", "synchronized",
                            "thread safety", "thread safe", "race condition",
                            "deadlock", "executor service", "volatile", "locks",
                            "concurrenthashmap", "concurrent hash map"
                    ),
                    resource("Oracle Java Concurrency Tutorial",
                            "https://docs.oracle.com/javase/tutorial/essential/concurrency/"),
                    resource("Java Concurrency API Reference",
                            "https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/package-summary.html")
            ),
            topic(
                    "jdbc",
                    "JDBC and Database Connectivity",
                    "Connect Java applications to relational databases with "
                            + "prepared statements, result sets and safe resource handling.",
                    List.of(
                            "jdbc", "database connectivity", "preparedstatement",
                            "prepared statement", "resultset", "result set",
                            "jdbc connection", "jdbc driver", "connection pooling"
                    ),
                    resource("Oracle JDBC Database Access Tutorial",
                            "https://docs.oracle.com/javase/tutorial/jdbc/"),
                    resource("Java JDBC API Reference",
                            "https://docs.oracle.com/en/java/javase/17/docs/api/java.sql/java/sql/package-summary.html")
            ),
            topic(
                    "spring-core",
                    "Spring Core and Dependency Injection",
                    "Understand inversion of control, dependency injection, "
                            + "bean scopes and lifecycle to build loosely coupled components.",
                    List.of(
                            "spring core", "dependency injection", "inversion of control",
                            "ioc container", "spring bean", "bean lifecycle",
                            "bean scope", "applicationcontext", "autowired"
                    ),
                    resource("Spring IoC Container and Beans",
                            "https://docs.spring.io/spring-framework/reference/core/beans.html"),
                    resource("Spring Dependency Injection Guide",
                            "https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html")
            ),
            topic(
                    "spring-boot",
                    "Spring Boot Fundamentals",
                    "Configure Spring Boot applications with starters, "
                            + "auto-configuration and externalized settings.",
                    List.of(
                            "spring boot", "springboot", "spring boot fundamentals",
                            "spring boot configuration", "auto configuration",
                            "autoconfiguration", "spring boot starter",
                            "application properties", "configuration properties"
                    ),
                    resource("Spring Boot Reference Documentation",
                            "https://docs.spring.io/spring-boot/reference/"),
                    resource("Building an Application with Spring Boot",
                            "https://spring.io/guides/gs/spring-boot/")
            ),
            topic(
                    "rest-api",
                    "REST API Development",
                    "Design HTTP endpoints with appropriate methods, status "
                            + "codes, request validation and JSON responses using Spring MVC.",
                    List.of(
                            "rest", "restful", "rest api", "rest api development",
                            "http methods", "http endpoint", "api endpoint",
                            "request mapping", "restcontroller", "endpoint design"
                    ),
                    resource("Building a REST Service with Spring",
                            "https://spring.io/guides/gs/rest-service/"),
                    resource("Spring MVC Annotated Controllers",
                            "https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller.html")
            ),
            topic(
                    "spring-data-jpa",
                    "Spring Data JPA and Hibernate",
                    "Map entities and relationships, use repositories and "
                            + "understand persistence behavior with JPA and Hibernate.",
                    List.of(
                            "jpa", "spring data jpa", "hibernate", "orm",
                            "persistence context", "entity mapping", "entity relationship",
                            "dao", "data access object", "dao layer", "repository layer",
                            "repository pattern", "service layer", "crudrepository"
                    ),
                    resource("Spring Data JPA Reference",
                            "https://docs.spring.io/spring-data/jpa/reference/"),
                    resource("Accessing Data with JPA",
                            "https://spring.io/guides/gs/accessing-data-jpa/")
            ),
            topic(
                    "transactions",
                    "Transaction Management",
                    "Apply transaction boundaries and understand commit, "
                            + "rollback, propagation and isolation for consistent writes.",
                    List.of(
                            "transaction", "transactions", "transaction management",
                            "transactional", "rollback", "commit", "transaction isolation",
                            "transaction propagation", "acid properties"
                    ),
                    resource("Spring Framework Transaction Management",
                            "https://docs.spring.io/spring-framework/reference/data-access/transaction.html"),
                    resource("Spring Data JPA Transactionality",
                            "https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html")
            ),
            topic(
                    "sql-mysql",
                    "SQL Queries and MySQL Fundamentals",
                    "Practise SELECT queries, filtering, joins and aggregates "
                            + "while learning the MySQL relational database basics.",
                    List.of(
                            "sql", "mysql", "select query", "sql query", "sql queries",
                            "join", "joins", "group by", "subquery", "aggregate query",
                            "mysql fundamentals", "mysql query"
                    ),
                    resource("MySQL Tutorial",
                            "https://dev.mysql.com/doc/mysql-tutorial-excerpt/8.0/en/"),
                    resource("SQLBolt Interactive SQL Lessons",
                            "https://sqlbolt.com/"),
                    resource("MySQL 8.0 Reference Manual",
                            "https://dev.mysql.com/doc/refman/8.0/en/")
            ),
            topic(
                    "database-design",
                    "Relational Database Design and Normalization",
                    "Design normalized tables, keys and relationships to "
                            + "protect data integrity and reduce duplication.",
                    List.of(
                            "database design", "relational database design",
                            "database normalization", "normalization",
                            "schema design", "database schema", "relational modeling",
                            "referential integrity", "foreign key", "primary key",
                            "table relationships", "data integrity"
                    ),
                    resource("Database Normalization (IBM)",
                            "https://www.ibm.com/think/topics/database-normalization"),
                    resource("MySQL Foreign Key Constraints",
                                    "https://docs.oracle.com/cd/E17952_01/mysql-8.0-en/constraint-foreign-key.html")
            ),
            topic(
                    "html-css",
                    "HTML and CSS Fundamentals",
                    "Structure semantic, accessible pages and create responsive "
                            + "layouts with core HTML and CSS.",
                    List.of(
                            "html", "css", "html css", "semantic html",
                            "responsive design", "css grid", "flexbox",
                            "web page structure", "frontend fundamentals"
                    ),
                    resource("MDN Structuring Content with HTML",
                            "https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/Structuring_content"),
                    resource("MDN CSS Styling Basics",
                            "https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/Styling_basics")
            ),
            topic(
                    "javascript-frameworks",
                    "JavaScript and Frontend Frameworks",
                    "Build browser-side behavior with JavaScript and strengthen "
                            + "component-based UI skills when they are part of your gaps.",
                    List.of(
                            "javascript", "typescript", "react", "dom manipulation",
                            "browser javascript", "frontend framework",
                            "javascript fundamentals"
                    ),
                    resource("MDN JavaScript Guide",
                            "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Guide"),
                    resource("MDN JavaScript Reference",
                            "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference")
            ),
            topic(
                    "testing",
                    "Java and Spring Testing",
                    "Write focused unit and integration tests and use JUnit "
                            + "and Spring Boot support for repeatable verification.",
                    List.of(
                            "testing", "unit testing", "integration testing",
                            "junit", "mockmvc", "spring boot test",
                            "test driven development"
                    ),
                    resource("JUnit User Guide",
                            "https://junit.org/junit5/docs/current/user-guide/"),
                    resource("Spring Boot Testing Reference",
                            "https://docs.spring.io/spring-boot/reference/testing/")
            )
    );

    private static final List<Resource> REACT_RESOURCES = List.of(
            resource("React Learn",
                    "https://react.dev/learn"),
            resource("React Reference",
                    "https://react.dev/reference/react"),
            resource("MDN JavaScript Guide",
                    "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Guide")
    );

    private static final List<Resource> TYPESCRIPT_RESOURCES = List.of(
            resource("TypeScript Handbook",
                    "https://www.typescriptlang.org/docs/handbook/intro.html"),
            resource("MDN JavaScript Guide",
                    "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Guide")
    );

    private final SkillGapAnalysisService skillGapAnalysisService;
    private final PreparationProgressRepository progressRepository;

    public PreparationHubService(
            SkillGapAnalysisService skillGapAnalysisService,
            PreparationProgressRepository progressRepository
    ) {
        this.skillGapAnalysisService = skillGapAnalysisService;
        this.progressRepository = progressRepository;
    }

    @Transactional(readOnly = true)
    public PreparationHubResponse getHub(Long userId) {
        List<Topic> recommendedTopics = recommendedTopics(userId);
        Map<String, Boolean> completedByTopic = completionByTopic(
                progressRepository.findByUserId(userId),
                recommendedTopics
        );

        List<Topic> topics = recommendedTopics.stream()
                .map(topic -> new Topic(
                        topic.id(),
                        topic.name(),
                        topic.description(),
                        topic.priority(),
                        completedByTopic.getOrDefault(topic.id(), false),
                        topic.resources()
                ))
                .toList();
        int completed = (int) topics.stream()
                .filter(Topic::completed)
                .count();
        int percentage = topics.isEmpty()
                ? 0
                : (int) Math.round(completed * 100.0 / topics.size());

        return new PreparationHubResponse(
                topics, topics.size(), completed, percentage
        );
    }

    @Transactional
    public PreparationHubResponse setTopicCompleted(
            Long userId,
            String topicName,
            boolean completed
    ) {
        String normalizedName = normalize(topicName);
        Topic recommendedTopic = recommendedTopics(userId).stream()
                .filter(topic -> normalize(topic.name()).equals(normalizedName))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Recommended preparation topic not found."
                ));

        PreparationProgress progress = progressRepository
                .findByUserIdAndTopicName(userId, recommendedTopic.name())
                .orElseGet(() -> {
                    PreparationProgress newProgress =
                            new PreparationProgress();
                    newProgress.setUserId(userId);
                    newProgress.setTopicName(recommendedTopic.name());
                    return newProgress;
                });
        progress.setCompleted(completed);
        progress.setUpdatedAt(LocalDateTime.now());
        progressRepository.save(progress);
        return getHub(userId);
    }

    private List<Topic> recommendedTopics(Long userId) {
        SkillGapAnalysisResponse analysis =
                skillGapAnalysisService.analyze(userId);
        if (analysis.skillsRequiringImprovement() == null) {
            return List.of();
        }

        Map<String, Integer> priorityByTopic = new HashMap<>();
        Map<String, StringBuilder> evidenceByTopic = new HashMap<>();
        for (SkillGap gap : analysis.skillsRequiringImprovement()) {
            if (gap == null) {
                continue;
            }
            String evidence = topicEvidence(gap);
            for (TopicDefinition definition : TOPIC_CATALOG) {
                if (matchesAny(evidence, definition.aliases())) {
                    priorityByTopic.merge(
                            definition.id(),
                            priorityRank(gap.priority()),
                            Math::max
                    );
                    evidenceByTopic.computeIfAbsent(
                            definition.id(), ignored -> new StringBuilder()
                    ).append(' ').append(evidence);
                }
            }
        }

        return TOPIC_CATALOG.stream()
                .filter(definition ->
                        priorityByTopic.containsKey(definition.id()))
                .sorted(Comparator.comparingInt(
                        (TopicDefinition definition) ->
                                priorityByTopic.get(definition.id())
                ).reversed())
                .map(definition -> new Topic(
                        definition.id(),
                        definition.name(),
                        definition.description(),
                        priorityLabel(priorityByTopic.get(definition.id())),
                        false,
                        resourcesFor(
                                definition,
                                evidenceByTopic.get(definition.id()).toString()
                        )
                ))
                .toList();
    }

    private String topicEvidence(SkillGap gap) {
        List<String> evidence = new ArrayList<>();
        addIfPresent(evidence, gap.name());
        addIfPresent(evidence, gap.conceptMeaning());
        addAllIfPresent(evidence, gap.topicsToLearn());
        addAllIfPresent(evidence, gap.learningSequence());
        return String.join(" ", evidence);
    }

    private void addIfPresent(List<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    private void addAllIfPresent(List<String> values, List<String> items) {
        if (items != null) {
            items.stream()
                    .filter(item -> item != null && !item.isBlank())
                    .forEach(values::add);
        }
    }

    private boolean matchesAny(String evidence, List<String> aliases) {
        String normalizedEvidence = " " + normalize(evidence) + " ";
        return aliases.stream()
                .map(this::normalize)
                .anyMatch(alias ->
                        normalizedEvidence.contains(" " + alias + " ")
                );
    }

    private List<Resource> resourcesFor(
            TopicDefinition definition,
            String evidence
    ) {
        if (!definition.id().equals("javascript-frameworks")) {
            return definition.resources();
        }
        if (matchesAny(evidence, List.of("react"))) {
            return REACT_RESOURCES;
        }
        if (matchesAny(evidence, List.of("typescript"))) {
            return TYPESCRIPT_RESOURCES;
        }
        return definition.resources();
    }

    private Map<String, Boolean> completionByTopic(
            List<PreparationProgress> savedProgress,
            List<Topic> recommendedTopics
    ) {
        Map<String, Topic> topicsByName = new HashMap<>();
        Set<String> recommendedIds = recommendedTopics.stream()
                .map(Topic::id)
                .collect(java.util.stream.Collectors.toSet());
        recommendedTopics.forEach(topic ->
                topicsByName.put(normalize(topic.name()), topic)
        );

        Map<String, Boolean> canonicalProgress = new HashMap<>();
        Map<String, List<Boolean>> legacyProgress = new HashMap<>();
        for (PreparationProgress progress : savedProgress) {
            String savedName = normalize(progress.getTopicName());
            Topic canonicalTopic = topicsByName.get(savedName);
            if (canonicalTopic != null) {
                canonicalProgress.put(
                        canonicalTopic.id(),
                        Boolean.TRUE.equals(progress.getCompleted())
                );
                continue;
            }

            List<TopicDefinition> matches = legacyDefinitions(savedName);
            if (matches.size() == 1
                    && recommendedIds.contains(matches.get(0).id())) {
                legacyProgress.computeIfAbsent(
                        matches.get(0).id(), ignored -> new ArrayList<>()
                ).add(Boolean.TRUE.equals(progress.getCompleted()));
            }
        }

        Map<String, Boolean> completedByTopic = new HashMap<>();
        for (Topic topic : recommendedTopics) {
            boolean completed = canonicalProgress.containsKey(topic.id())
                    ? canonicalProgress.get(topic.id())
                    : legacyProgress.getOrDefault(topic.id(), List.of())
                            .stream()
                            .allMatch(Boolean::booleanValue)
                    && legacyProgress.containsKey(topic.id());
            completedByTopic.put(topic.id(), completed);
        }
        return completedByTopic;
    }

    private List<TopicDefinition> legacyDefinitions(String savedName) {
        if (matchesAny(savedName, List.of("concurrenthashmap", "concurrent hash map"))) {
            return TOPIC_CATALOG.stream()
                    .filter(definition ->
                            definition.id().equals("java-collections"))
                    .toList();
        }
        return TOPIC_CATALOG.stream()
                .filter(definition ->
                        matchesAny(savedName, definition.aliases()))
                .toList();
    }

    private int priorityRank(String priority) {
        if (priority == null) {
            return 1;
        }
        return switch (normalize(priority)) {
            case "critical" -> 4;
            case "high" -> 3;
            case "medium" -> 2;
            default -> 1;
        };
    }

    private String priorityLabel(int rank) {
        return switch (rank) {
            case 4 -> "Critical";
            case 3 -> "High";
            case 2 -> "Medium";
            default -> "Low";
        };
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static TopicDefinition topic(
            String id,
            String name,
            String description,
            List<String> aliases,
            Resource... resources
    ) {
        return new TopicDefinition(
                id, name, description, aliases, List.of(resources)
        );
    }

    private static Resource resource(String title, String url) {
        return new Resource(title, url);
    }

    private record TopicDefinition(
            String id,
            String name,
            String description,
            List<String> aliases,
            List<Resource> resources
    ) {
    }
}
