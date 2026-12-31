package com.hirepilot.backend.careerroadmap.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Milestone;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Phase;
import com.hirepilot.backend.careerroadmap.entity.CareerRoadmap;
import com.hirepilot.backend.careerroadmap.repository.CareerRoadmapRepository;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.repository.UserRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillEvidence;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class CareerRoadmapService {

    private static final TypeReference<List<Phase>> PHASE_LIST_TYPE =
            new TypeReference<>() {
            };

    private final UserRepository userRepository;
    private final CareerRoadmapRepository roadmapRepository;
    private final SkillGapAnalysisService skillGapAnalysisService;
    private final ObjectMapper objectMapper;

    public CareerRoadmapService(
            UserRepository userRepository,
            CareerRoadmapRepository roadmapRepository,
            SkillGapAnalysisService skillGapAnalysisService,
            ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.roadmapRepository = roadmapRepository;
        this.skillGapAnalysisService = skillGapAnalysisService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CareerRoadmapResponse getRoadmap(Long userId) {
        User user = lockUser(userId);
        String role = targetRole(user);
        CareerRoadmap roadmap = roadmapRepository.findByUserId(userId)
                .orElse(null);
        if (roadmap != null && role.equals(roadmap.getTargetRole())) {
            return toResponse(roadmap);
        }
        return rebuild(user, roadmap);
    }

    @Transactional
    public CareerRoadmapResponse refreshRoadmap(Long userId) {
        User user = lockUser(userId);
        return rebuild(
                user,
                roadmapRepository.findByUserId(userId).orElse(null)
        );
    }

    @Transactional
    public CareerRoadmapResponse setMilestoneCompleted(
            Long userId,
            String milestoneId,
            boolean completed
    ) {
        lockUser(userId);
        CareerRoadmap roadmap = roadmapRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No career roadmap has been generated yet."
                ));
        List<Phase> phases = readPhases(roadmap.getRoadmapData());
        boolean found = false;
        List<Phase> updatedPhases = new ArrayList<>();
        for (Phase phase : phases) {
            List<Milestone> milestones = new ArrayList<>();
            for (Milestone milestone : phase.milestones()) {
                if (milestone.id().equals(milestoneId)) {
                    milestones.add(new Milestone(
                            milestone.id(), milestone.title(), completed
                    ));
                    found = true;
                } else {
                    milestones.add(milestone);
                }
            }
            updatedPhases.add(new Phase(
                    phase.id(), phase.title(), phase.description(),
                    phase.priority(), phase.topics(), milestones
            ));
        }
        if (!found) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Roadmap milestone not found."
            );
        }

        roadmap.setRoadmapData(writePhases(updatedPhases));
        roadmap.setUpdatedAt(LocalDateTime.now());
        return toResponse(roadmapRepository.save(roadmap));
    }

    private User lockUser(Long userId) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found."
                ));
    }

    private CareerRoadmapResponse rebuild(
            User user,
            CareerRoadmap existing
    ) {
        String role = targetRole(user);
        SkillGapAnalysisResponse skillGap = availableSkillGap(user.getId());
        List<Phase> phases = buildPhases(role, skillGap);
        if (existing != null) {
            Set<String> completedIds = completedMilestoneIds(
                    readPhases(existing.getRoadmapData())
            );
            phases = applyCompletedMilestones(phases, completedIds);
        }

        LocalDateTime now = LocalDateTime.now();
        CareerRoadmap roadmap = existing == null
                ? new CareerRoadmap()
                : existing;
        roadmap.setUserId(user.getId());
        roadmap.setTargetRole(role);
        roadmap.setRoadmapData(writePhases(phases));
        roadmap.setGeneratedAt(now);
        roadmap.setCompletedEvaluationCount(skillGap == null
                ? 0
                : skillGap.completedEvaluationCount());
        roadmap.setResumeAnalysisAvailable(skillGap != null);
        roadmap.setUpdatedAt(now);
        return toResponse(roadmapRepository.save(roadmap));
    }

    private SkillGapAnalysisResponse availableSkillGap(Long userId) {
        try {
            return skillGapAnalysisService.analyze(userId);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return null;
            }
            throw exception;
        }
    }

    private String targetRole(User user) {
        if (user.getTargetRole() == null || user.getTargetRole().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Choose a target role in your profile to generate a roadmap."
            );
        }
        return user.getTargetRole().trim();
    }

    private List<Phase> buildPhases(
            String role,
            SkillGapAnalysisResponse skillGap
    ) {
        List<SkillGap> gaps = skillGap == null
                ? List.of()
                : skillGap.skillsRequiringImprovement();
        List<SkillEvidence> skills = skillGap == null
                ? List.of()
                : skillGap.identifiedSkills();
        int evaluationCount = skillGap == null
                ? 0
                : skillGap.completedEvaluationCount();
        RoleProfile profile = roleProfile(role, skills);

        List<SkillGap> prioritizedGaps = gaps.stream()
                .limit(3)
                .toList();
        LinkedHashSet<String> gapTopics = new LinkedHashSet<>();
        for (SkillGap gap : prioritizedGaps) {
            gapTopics.add(gap.name());
            if (gap.topicsToLearn() != null) {
                gap.topicsToLearn().stream()
                        .filter(topic -> topic != null && !topic.isBlank())
                        .limit(2)
                        .forEach(gapTopics::add);
            }
        }
        if (gapTopics.isEmpty()) {
            profile.coreTopics().stream().limit(2).forEach(gapTopics::add);
        }

        List<String> gapMilestones = new ArrayList<>();
        for (SkillGap gap : prioritizedGaps.stream().limit(2).toList()) {
            gapMilestones.add("Review " + gap.name() + " fundamentals");
            gapMilestones.add("Apply " + gap.name() + " in a small example");
        }
        if (gapMilestones.isEmpty()) {
            gapMilestones.add("Review core requirements for " + role);
            gapMilestones.add("Complete a baseline skills self-check");
        }

        List<String> foundationMilestones = profile.coreTopics().stream()
                .limit(3)
                .map(topic -> "Complete a focused lesson on " + topic)
                .toList();

        List<String> projectMilestones = List.of(
                "Plan a small " + profile.projectType() + " for " + role,
                "Build the core feature using the selected role skills",
                "Document the design choices and outcome"
        );
        List<String> qualityMilestones = List.of(
                "Add automated tests for the main workflow",
                "Review error handling, accessibility, and edge cases",
                "Prepare a repeatable build or deployment"
        );

        List<String> interviewMilestones = new ArrayList<>();
        if (evaluationCount > 0) {
            for (SkillGap gap : prioritizedGaps.stream().limit(2).toList()) {
                interviewMilestones.add(
                        "Practice explaining " + gap.name() + " clearly"
                );
            }
            interviewMilestones.add(
                    "Complete another role-focused mock interview"
            );
        } else {
            interviewMilestones.add(
                    "Complete your first role-focused mock interview"
            );
            interviewMilestones.add(
                    "Practice explaining your project and technical decisions"
            );
        }

        String gapPriority = highestPriority(prioritizedGaps);
        String foundationPriority =
                "Critical".equals(gapPriority) || "High".equals(gapPriority)
                        ? "High"
                        : "Medium";
        return List.of(
                phase(role, 1, "Close priority gaps",
                        skillGap == null
                                ? "Start with role-specific foundations because "
                                        + "no saved profile evidence is available yet."
                                : "Start with areas flagged by the saved resume "
                                        + "analysis and completed interviews.",
                        gapPriority, List.copyOf(gapTopics), gapMilestones),
                phase(role, 2, "Build role foundations",
                        "Develop the core technical skills used in "
                                + profile.familyName() + " work.",
                        foundationPriority,
                        profile.coreTopics(), foundationMilestones),
                phase(role, 3, "Apply skills in a project",
                        "Turn role-specific learning into a practical "
                                + profile.projectType() + ".",
                        "Medium", profile.projectTopics(), projectMilestones),
                phase(role, 4, "Practice quality and delivery",
                        "Make your work reliable, reviewable, and ready to "
                                + "share.",
                        "Medium", profile.qualityTopics(), qualityMilestones),
                phase(role, 5, "Prepare for interviews",
                        "Show how your skills and project decisions fit "
                                + "the selected role.",
                        evaluationCount > 0 && !prioritizedGaps.isEmpty()
                                ? gapPriority
                                : "Medium",
                        profile.interviewTopics(), interviewMilestones)
        );
    }

    private Phase phase(
            String role,
            int phaseNumber,
            String title,
            String description,
            String priority,
            List<String> topics,
            List<String> milestoneTitles
    ) {
        String phaseId = "phase-" + phaseNumber;
        LinkedHashSet<String> distinctTitles = new LinkedHashSet<>(
                milestoneTitles
        );
        List<Milestone> milestones = distinctTitles.stream()
                .map(titleText -> new Milestone(
                        milestoneId(role, title, titleText),
                        titleText,
                        false
                ))
                .toList();
        return new Phase(
                phaseId,
                title,
                description,
                priority,
                List.copyOf(new LinkedHashSet<>(topics)),
                milestones
        );
    }

    private String milestoneId(String role, String phase, String title) {
        String source = role.toLowerCase(Locale.ROOT)
                + "|" + phase + "|" + title;
        return UUID.nameUUIDFromBytes(
                source.getBytes(StandardCharsets.UTF_8)
        ).toString();
    }

    private String highestPriority(List<SkillGap> gaps) {
        for (SkillGap gap : gaps) {
            if ("Critical".equalsIgnoreCase(gap.priority())) {
                return "Critical";
            }
        }
        for (SkillGap gap : gaps) {
            if ("High".equalsIgnoreCase(gap.priority())) {
                return "High";
            }
        }
        for (SkillGap gap : gaps) {
            if ("Medium".equalsIgnoreCase(gap.priority())) {
                return "Medium";
            }
        }
        return gaps.isEmpty() ? "Medium" : "Low";
    }

    private RoleProfile roleProfile(
            String role,
            List<SkillEvidence> skills
    ) {
        String normalized = role.toLowerCase(Locale.ROOT);
        if (hasAny(normalized, "full stack", "full-stack", "fullstack")) {
            String stack = knownSkill(skills, "Node.js", "Java", "Python");
            return new RoleProfile(
                    "full-stack development",
                    List.of(stack + " backend services",
                            "React or component-based frontend",
                            "REST API integration",
                            "SQL and data modeling"),
                    List.of("Full-stack portfolio application",
                            "Client-server data flow",
                            "Role-relevant database"),
                    List.of("End-to-end tests",
                            "API validation",
                            "Build and deployment workflow"),
                    List.of("Explain frontend and backend trade-offs",
                            "Discuss API and data design",
                            "Review role-specific interview feedback"),
                    "full-stack application"
            );
        }
        if (hasAny(normalized, "backend", "back-end", "server side",
                "server-side", "api engineer", "java developer",
                "python developer", "spring boot developer")) {
            String stack = knownSkill(skills, "Java", "Python", "Node.js",
                    "C#", "Go");
            return new RoleProfile(
                    "backend engineering",
                    List.of(stack + " service development",
                            "REST API design",
                            "SQL and data modeling",
                            "Authentication and authorization"),
                    List.of("Backend service for a role-relevant use case",
                            "API contracts and persistence",
                            "Error handling and validation"),
                    List.of("Service and API tests",
                            "Logging and error handling",
                            "Build and deployment basics"),
                    List.of("Explain API and data decisions",
                            "Review backend interview feedback",
                            "Practice system and code walkthroughs"),
                    "backend service"
            );
        }
        if (hasAny(normalized, "frontend", "front-end", "front end",
                "ui engineer", "web developer", "react developer")) {
            String framework = knownSkill(skills, "React", "Angular", "Vue");
            return new RoleProfile(
                    "frontend development",
                    List.of(framework + " components and state",
                            "JavaScript and TypeScript",
                            "Responsive CSS and layout",
                            "Accessibility and browser behavior"),
                    List.of("Responsive interface for a real user flow",
                            "Component structure and state",
                            "Accessible interaction patterns"),
                    List.of("Component and browser tests",
                            "Keyboard and screen-size checks",
                            "Performance and error states"),
                    List.of("Explain component and state choices",
                            "Review frontend interview feedback",
                            "Practice a UI code walkthrough"),
                    "responsive web application"
            );
        }
        if (hasAny(normalized, "data scientist", "machine learning",
                "ml engineer")) {
            return new RoleProfile(
                    "data science and machine learning",
                    List.of(knownSkill(skills, "Python", "R")
                                    + " for data work",
                            "Statistics and experimental design",
                            "Feature engineering and model evaluation",
                            "Responsible machine learning"),
                    List.of("End-to-end analysis or prediction project",
                            "Data quality and feature preparation",
                            "Model evaluation and limitations"),
                    List.of("Reproducible experiments",
                            "Validation and leakage checks",
                            "Clear visual and written communication"),
                    List.of("Explain model choices and metrics",
                            "Review statistics and ML interview feedback",
                            "Discuss limitations and responsible use"),
                    "data science project"
            );
        }
        if (hasAny(normalized, "data engineer", "analytics engineer")) {
            return new RoleProfile(
                    "data engineering",
                    List.of("SQL and query performance",
                            knownSkill(skills, "Python", "Java", "Scala")
                                    + " for data pipelines",
                            "Data modeling and warehouses",
                            "Batch and streaming fundamentals"),
                    List.of("Reliable ingestion and transformation pipeline",
                            "Data quality checks",
                            "Warehouse-ready data model"),
                    List.of("Pipeline tests and observability",
                            "Scheduling and recovery",
                            "Cloud storage and access patterns"),
                    List.of("Explain pipeline and data model decisions",
                            "Review SQL and data engineering feedback",
                            "Practice reliability scenarios"),
                    "data pipeline"
            );
        }
        if (hasAny(normalized, "data analyst", "business analyst",
                "analytics")) {
            return new RoleProfile(
                    "data analysis",
                    List.of("SQL joins, aggregation, and filtering",
                            "Data cleaning and validation",
                            "Descriptive statistics",
                            "Dashboard and data storytelling"),
                    List.of("Analyze a role-relevant dataset",
                            "Create a clear dashboard",
                            "Translate results into recommendations"),
                    List.of("Check data quality and assumptions",
                            "Validate metrics and calculations",
                            "Present concise findings"),
                    List.of("Explain analytical choices",
                            "Review SQL and statistics feedback",
                            "Practice communicating insights"),
                    "data analysis project"
            );
        }
        if (hasAny(normalized, "devops", "cloud engineer",
                "site reliability", "platform engineer", "sre")) {
            return new RoleProfile(
                    "DevOps and cloud engineering",
                    List.of("Linux and networking fundamentals",
                            "Containers and orchestration",
                            "CI/CD pipelines",
                            "Cloud infrastructure and monitoring"),
                    List.of("Deploy a small service to a cloud environment",
                            "Automate build and release steps",
                            "Add service health monitoring"),
                    List.of("Infrastructure as code",
                            "Observability and incident response",
                            "Security and secrets handling"),
                    List.of("Explain deployment and reliability choices",
                            "Review cloud and networking feedback",
                            "Practice incident scenarios"),
                    "deployed cloud service"
            );
        }
        if (hasAny(normalized, "mobile", "android", "ios", "flutter",
                "react native")) {
            String platform = hasAny(normalized, "ios")
                    ? "iOS and Swift"
                    : hasAny(normalized, "android")
                    ? "Android and Kotlin"
                    : "Flutter or native mobile development";
            return new RoleProfile(
                    "mobile development",
                    List.of(platform,
                            "Mobile UI state and navigation",
                            "Local persistence and API integration",
                            "Platform accessibility"),
                    List.of("Build a focused mobile user flow",
                            "Connect to a persistent data source",
                            "Handle offline and loading states"),
                    List.of("Unit and UI tests",
                            "Device-size and accessibility checks",
                            "App packaging and release basics"),
                    List.of("Explain state and platform decisions",
                            "Review mobile interview feedback",
                            "Practice a project walkthrough"),
                    "mobile application"
            );
        }
        if (hasAny(normalized, "quality assurance", "qa engineer",
                "test engineer", "software tester")) {
            return new RoleProfile(
                    "quality engineering",
                    List.of("Test design and boundary analysis",
                            knownSkill(skills, "Java", "Python", "JavaScript")
                                    + " test automation",
                            "API and integration testing",
                            "CI test strategy"),
                    List.of("Build a test plan for a realistic workflow",
                            "Automate critical regression checks",
                            "Validate API behavior"),
                    List.of("Reliable test data and fixtures",
                            "Failure diagnosis and reporting",
                            "Performance and accessibility testing"),
                    List.of("Explain test coverage decisions",
                            "Review automation interview feedback",
                            "Practice defect triage"),
                    "automated test suite"
            );
        }
        if (hasAny(normalized, "security", "cybersecurity",
                "application security")) {
            return new RoleProfile(
                    "security engineering",
                    List.of("Secure coding and threat modeling",
                            "Identity, access, and session security",
                            "Web application risks and mitigations",
                            "Security testing fundamentals"),
                    List.of("Threat-model a role-relevant application",
                            "Implement and test secure access controls",
                            "Document mitigations and residual risks"),
                    List.of("Dependency and configuration review",
                            "Security test cases",
                            "Incident response fundamentals"),
                    List.of("Explain security trade-offs",
                            "Review security interview feedback",
                            "Practice threat analysis"),
                    "security review project"
            );
        }

        LinkedHashSet<String> observedSkills = new LinkedHashSet<>();
        for (SkillEvidence skill : skills) {
            observedSkills.add(skill.name());
            if (observedSkills.size() == 3) {
                break;
            }
        }
        List<String> foundations = new ArrayList<>();
        foundations.add(role + " core concepts");
        foundations.addAll(observedSkills);
        foundations.add("Role-relevant data and APIs");
        return new RoleProfile(
                role,
                List.copyOf(foundations.stream().distinct().limit(4).toList()),
                List.of("Build a practical " + role + " project",
                        "Apply core role concepts",
                        "Document implementation decisions"),
                List.of("Add automated tests",
                        "Review reliability and edge cases",
                        "Prepare a repeatable build"),
                List.of("Practice explaining role-specific decisions",
                        "Review saved interview feedback",
                        "Complete a role-focused mock interview"),
                role.toLowerCase(Locale.ROOT) + " project"
        );
    }

    private String knownSkill(
            List<SkillEvidence> skills,
            String... candidates
    ) {
        for (String candidate : candidates) {
            boolean found = skills.stream().anyMatch(skill ->
                    skill.name().equalsIgnoreCase(candidate)
            );
            if (found) {
                return candidate;
            }
        }
        return candidates[0];
    }

    private boolean hasAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> completedMilestoneIds(List<Phase> phases) {
        LinkedHashSet<String> completed = new LinkedHashSet<>();
        for (Phase phase : phases) {
            for (Milestone milestone : phase.milestones()) {
                if (milestone.completed()) {
                    completed.add(milestone.id());
                }
            }
        }
        return completed;
    }

    private List<Phase> applyCompletedMilestones(
            List<Phase> phases,
            Set<String> completedIds
    ) {
        return phases.stream()
                .map(phase -> new Phase(
                        phase.id(),
                        phase.title(),
                        phase.description(),
                        phase.priority(),
                        phase.topics(),
                        phase.milestones().stream()
                                .map(milestone -> new Milestone(
                                        milestone.id(),
                                        milestone.title(),
                                        completedIds.contains(milestone.id())
                                ))
                                .toList()
                ))
                .toList();
    }

    private CareerRoadmapResponse toResponse(CareerRoadmap roadmap) {
        List<Phase> phases = readPhases(roadmap.getRoadmapData());
        int completed = 0;
        int total = 0;
        String nextMilestone = null;
        for (Phase phase : phases) {
            for (Milestone milestone : phase.milestones()) {
                total++;
                if (milestone.completed()) {
                    completed++;
                } else if (nextMilestone == null) {
                    nextMilestone = milestone.title();
                }
            }
        }
        int percentage = total == 0
                ? 0
                : (int) Math.round(completed * 100.0 / total);
        return new CareerRoadmapResponse(
                roadmap.getTargetRole(),
                phases,
                percentage,
                completed,
                total,
                nextMilestone,
                roadmap.getCompletedEvaluationCount(),
                Boolean.TRUE.equals(roadmap.getResumeAnalysisAvailable()),
                roadmap.getGeneratedAt().toString()
        );
    }

    private List<Phase> readPhases(String data) {
        try {
            return objectMapper.readValue(data, PHASE_LIST_TYPE);
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Saved career roadmap data is invalid."
            );
        }
    }

    private String writePhases(List<Phase> phases) {
        try {
            return objectMapper.writeValueAsString(phases);
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Career roadmap could not be saved."
            );
        }
    }

    private record RoleProfile(
            String familyName,
            List<String> coreTopics,
            List<String> projectTopics,
            List<String> qualityTopics,
            List<String> interviewTopics,
            String projectType
    ) {
    }
}
