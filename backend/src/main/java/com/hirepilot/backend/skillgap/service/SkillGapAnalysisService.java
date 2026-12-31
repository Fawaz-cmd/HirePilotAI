package com.hirepilot.backend.skillgap.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.entity.User;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewQuestion;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewQuestionRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.repository.UserRepository;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillEvidence;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.StrengthEvidence;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SkillGapAnalysisService {

    private static final String EVIDENCE_NOTICE =
            "Role requirements are limited to saved resume analysis and "
                    + "concepts actually evaluated in interviews. A skill "
                    + "not mentioned in these sources is unassessed, not "
                    + "assumed missing.";

    private final UserRepository userRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository sessionRepository;
    private final InterviewAnswerRepository answerRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final InterviewQuestionRepository questionRepository;
    private final ObjectMapper objectMapper;

    public SkillGapAnalysisService(
            UserRepository userRepository,
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository sessionRepository,
            InterviewAnswerRepository answerRepository,
            InterviewEvaluationRepository evaluationRepository,
            InterviewQuestionRepository questionRepository,
            ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.sessionRepository = sessionRepository;
        this.answerRepository = answerRepository;
        this.evaluationRepository = evaluationRepository;
        this.questionRepository = questionRepository;
        this.objectMapper = objectMapper;
    }

    public SkillGapAnalysisResponse analyze(Long userId) {
        try {
            return analyzeValidated(userId);
        } catch (InvalidSavedAnalysisException exception) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Saved analysis data is invalid. Please analyze the "
                            + "resume again."
            );
        }
    }

    private SkillGapAnalysisResponse analyzeValidated(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found."
                ));

        List<Resume> resumes = resumeRepository
                .findByUserIdOrderByUploadTimestampDesc(userId);
        if (resumes.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No resume found for this user."
            );
        }

        List<String> resumeSkills = List.of();
        List<String> resumeGaps = List.of();
        boolean foundInvalidAnalysis = false;
        boolean foundUsableAnalysis = false;
        for (Resume resume : resumes) {
            var savedAnalysis = resumeAnalysisRepository.findByResumeId(
                    resume.getId()
            );
            if (savedAnalysis.isEmpty()) {
                continue;
            }
            try {
                ResumeAnalysis analysis = savedAnalysis.get();
                resumeSkills = normalizeSkills(readStringArray(
                        analysis.getTechnicalSkills()
                ));
                resumeGaps = readStringArray(analysis.getSkillGaps());
                readStringArray(analysis.getStrengths());
                foundUsableAnalysis = true;
                break;
            } catch (InvalidSavedAnalysisException exception) {
                foundInvalidAnalysis = true;
            }
        }
        if (!foundUsableAnalysis) {
            if (foundInvalidAnalysis) {
                throw new InvalidSavedAnalysisException();
            }
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "No analyzed resume is available for this user."
            );
        }

        List<InterviewSession> sessions =
                sessionRepository.findAllByUserId(userId);
        Map<Long, InterviewSession> sessionsById = new LinkedHashMap<>();
        for (InterviewSession session : sessions) {
            sessionsById.put(session.getId(), session);
        }

        List<InterviewAnswer> answers = sessionsById.isEmpty()
                ? List.of()
                : answerRepository.findAllBySessionIdIn(
                        sessionsById.keySet()
                );
        Map<Long, InterviewAnswer> answersById = new LinkedHashMap<>();
        Set<Long> questionIds = new LinkedHashSet<>();
        for (InterviewAnswer answer : answers) {
            if (sessionsById.containsKey(answer.getSessionId())) {
                answersById.put(answer.getId(), answer);
                questionIds.add(answer.getQuestionId());
            }
        }

        List<InterviewEvaluation> evaluations = answersById.isEmpty()
                ? List.of()
                : evaluationRepository.findAllByAnswerIdInAndStatus(
                        answersById.keySet(), "COMPLETED"
                );

        Map<Long, InterviewQuestion> questionsById = new LinkedHashMap<>();
        if (!questionIds.isEmpty()) {
            for (InterviewQuestion question :
                    questionRepository.findAllById(questionIds)) {
                questionsById.put(question.getId(), question);
            }
        }

        Map<String, SkillAccumulator> identified = new LinkedHashMap<>();
        for (String skill : resumeSkills) {
            accumulator(identified, skill).resumeMentioned = true;
        }

        Map<String, GapAccumulator> interviewGaps = new LinkedHashMap<>();
        List<StrengthEvidence> strongSkills = new ArrayList<>();
        Set<String> seenStrengths = new LinkedHashSet<>();
        List<Double> readinessScores = new ArrayList<>();
        Set<Long> evaluatedSessionIds = new LinkedHashSet<>();

        for (InterviewEvaluation evaluation : evaluations) {
            InterviewAnswer answer = answersById.get(evaluation.getAnswerId());
            if (answer == null) {
                continue;
            }
            InterviewSession session = sessionsById.get(answer.getSessionId());
            if (session == null) {
                continue;
            }

            evaluatedSessionIds.add(session.getId());
            Double score = mean(evaluation.getScore(),
                    evaluation.getTechnicalAccuracy());
            if (score != null) {
                readinessScores.add(score);
            }

            InterviewQuestion question =
                    questionsById.get(answer.getQuestionId());
            String questionText = question == null
                    ? ""
                    : question.getQuestionText();
            List<String> strengths = readStringArray(
                    evaluation.getStrengths()
            );
            List<String> weaknesses = readStringArray(
                    evaluation.getWeaknesses()
            );
            List<String> suggestions = readImprovementSuggestions(
                    evaluation.getFeedback()
            );
            String referenceAnswer = readReferenceAnswer(
                    evaluation.getIdealAnswerPoints()
            );

            String evaluationText = join(
                    questionText, strengths, weaknesses, suggestions
            );
            Set<String> scoredSkills = new LinkedHashSet<>();
            for (String strength : strengths) {
                String demonstratedSkill = recognizedSkill(
                        strength, resumeSkills
                );
                if (demonstratedSkill != null) {
                    SkillAccumulator skill = accumulator(
                            identified, demonstratedSkill
                    );
                    if (scoredSkills.add(key(skill.name))) {
                        skill.addScore(score);
                    }
                    skill.strengths.add(strength);
                    addStrength(strongSkills, seenStrengths,
                            demonstratedSkill, "INTERVIEW");
                }
            }
            for (String resumeSkill : resumeSkills) {
                if (containsPhrase(evaluationText, resumeSkill)) {
                    SkillAccumulator skill =
                            accumulator(identified, resumeSkill);
                    if (scoredSkills.add(key(skill.name))) {
                        skill.addScore(score);
                    }
                    for (String strength : strengths) {
                        if (containsPhrase(strength, resumeSkill)) {
                            skill.strengths.add(strength);
                        }
                    }
                    for (String weakness : weaknesses) {
                        if (containsPhrase(weakness, resumeSkill)) {
                            skill.weaknesses.add(weakness);
                        }
                    }
                }
            }

            if (weaknesses.isEmpty() && score != null && score < 6.0
                    && !questionText.isBlank()) {
                weaknesses = List.of("Interview topic: "
                        + truncate(questionText, 140));
            }
            for (String weakness : weaknesses) {
                String topic = consolidatedTopic(
                        join(questionText, List.of(),
                                List.of(weakness), suggestions),
                        resumeSkills
                );
                String gapName = topic == null
                        ? "Other interview observations"
                        : topic;
                GapAccumulator gap = gapAccumulator(
                        interviewGaps, gapName
                );
                gap.add(answer.getId(), score, weakness, questionText,
                        suggestions, referenceAnswer);
                if (topic != null) {
                    SkillAccumulator skill = accumulator(identified, topic);
                    if (scoredSkills.add(key(skill.name))) {
                        skill.addScore(score);
                    }
                    skill.weaknesses.add(weakness);
                }
            }
        }

        List<SkillEvidence> skillEvidence = identified.values().stream()
                .map(SkillAccumulator::toEvidence)
                .toList();
        List<StrengthEvidence> demonstratedStrongSkills = strongSkills.stream()
                .filter(strength -> {
                    SkillAccumulator skill = identified.get(
                            key(strength.name())
                    );
                    if (skill == null) {
                        return false;
                    }
                    SkillEvidence evidence = skill.toEvidence();
                    return "INTERVIEW".equals(strength.source())
                            && evidence.interviewScore() != null
                            && evidence.interviewScore() >= 76
                            && evidence.interviewWeaknesses().isEmpty();
                })
                .toList();

        List<SkillGap> gaps = new ArrayList<>();
        Set<String> seenResumeGaps = new LinkedHashSet<>();
        for (String resumeGap : resumeGaps) {
            String topic = consolidatedTopic(resumeGap, resumeSkills);
            String gapName = topic == null ? resumeGap : topic;
            if (!interviewGaps.containsKey(key(gapName))
                    && seenResumeGaps.add(key(gapName))) {
                gaps.add(resumeGap(gapName, user.getTargetRole()));
            }
        }
        for (GapAccumulator gap : interviewGaps.values()) {
            gaps.add(gap.toSkillGap(user.getTargetRole()));
        }
        gaps.sort(Comparator
                .comparingInt((SkillGap gap) -> priorityOrder(gap.priority()))
                .thenComparing((SkillGap gap) ->
                                roleRelevance(gap.name(), user.getTargetRole()),
                        Comparator.reverseOrder())
                .thenComparing((SkillGap gap) ->
                                gap.interviewEvidence() == null
                                        ? 0
                                        : gap.interviewEvidence().size(),
                        Comparator.reverseOrder())
                .thenComparing(SkillGap::name, String.CASE_INSENSITIVE_ORDER));

        Integer readiness = readinessScores.isEmpty()
                ? null
                : (int) Math.round(readinessScores.stream()
                        .mapToDouble(Double::doubleValue)
                        .average()
                        .orElseThrow() * 10.0);

        return new SkillGapAnalysisResponse(
                user.getTargetRole(),
                readiness,
                evaluatedSessionIds.size(),
                evaluations.size(),
                skillEvidence,
                demonstratedStrongSkills,
                gaps,
                EVIDENCE_NOTICE,
                LocalDateTime.now().toString()
        );
    }

    private List<String> readStringArray(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isArray()) {
                throw new InvalidSavedAnalysisException();
            }
            List<String> values = new ArrayList<>();
            for (JsonNode value : root) {
                if (value.isTextual() && !value.asText().isBlank()) {
                    values.add(value.asText().trim());
                }
            }
            return values;
        } catch (java.io.IOException exception) {
            throw new InvalidSavedAnalysisException();
        }
    }

    private List<String> normalizeSkills(List<String> values) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String value : values) {
            String skill = value.replaceAll("\\s+", " ").trim();
            String normalized = key(skill);
            if (normalized.isBlank()
                    || skill.length() > 80
                    || !skill.matches(
                            "[\\p{L}\\p{N}][\\p{L}\\p{N} .+#/&()_-]*"
                    )
                    || normalized.matches(
                            "^(strong|proficient|experienced|experience|"
                                    + "familiar|knowledge|expertise|skilled|"
                                    + "used|worked with|hands on|lack of|"
                                    + "absence of|limited|no demonstrated)"
                                    + " .*"
                    )) {
                continue;
            }
            unique.putIfAbsent(normalized, skill);
        }
        return List.copyOf(unique.values());
    }

    private List<String> readImprovementSuggestions(String feedbackJson) {
        if (feedbackJson == null || feedbackJson.isBlank()) {
            return List.of();
        }
        try {
            JsonNode feedback = objectMapper.readTree(feedbackJson);
            JsonNode suggestions = feedback == null
                    ? null
                    : feedback.get("improvementSuggestions");
            if (suggestions == null || !suggestions.isArray()) {
                return List.of();
            }
            List<String> values = new ArrayList<>();
            for (JsonNode suggestion : suggestions) {
                if (suggestion.isTextual()
                        && !suggestion.asText().isBlank()) {
                    values.add(suggestion.asText().trim());
                }
            }
            return values;
        } catch (java.io.IOException exception) {
            throw new InvalidSavedAnalysisException();
        }
    }

    private String readReferenceAnswer(String answerJson) {
        if (answerJson == null || answerJson.isBlank()) {
            return null;
        }
        try {
            JsonNode answer = objectMapper.readTree(answerJson);
            JsonNode sample = answer == null
                    ? null
                    : answer.get("sampleStrongAnswer");
            return sample != null && sample.isTextual()
                    && !sample.asText().isBlank()
                    ? sample.asText().trim()
                    : null;
        } catch (java.io.IOException exception) {
            throw new InvalidSavedAnalysisException();
        }
    }

    private SkillAccumulator accumulator(
            Map<String, SkillAccumulator> values,
            String name
    ) {
        return values.computeIfAbsent(key(name),
                ignored -> new SkillAccumulator(name));
    }

    private GapAccumulator gapAccumulator(
            Map<String, GapAccumulator> values,
            String name
    ) {
        return values.computeIfAbsent(key(name),
                ignored -> new GapAccumulator(name));
    }

    private SkillGap resumeGap(String name, String targetRole) {
        String role = targetRole == null || targetRole.isBlank()
                ? "your selected role"
                : targetRole;
        return new SkillGap(
                name,
                "RESUME_ANALYSIS",
                "Low",
                null,
                "The saved resume analysis flagged this area. This is a "
                        + "resume-evidence gap, not proof that you lack the skill.",
                "The stored analysis does not map this item to a specific "
                        + "role requirement for " + role
                        + "; confirm its relevance before prioritizing it.",
                List.of("Review the fundamentals of " + name,
                        "Compare the concept with the requirements for "
                                + role),
                List.of("Add a concise resume example demonstrating "
                        + name + " if you have used it."),
                List.of("Confirm the role relevance of " + name,
                        "Review the relevant fundamentals",
                        "Document or practice a real example"),
                List.of(),
                null
        );
    }

    private void addStrength(
            List<StrengthEvidence> values,
            Set<String> seen,
            String name,
            String source
    ) {
        String normalized = key(name);
        if (!normalized.isBlank() && seen.add(source + ":" + normalized)) {
            values.add(new StrengthEvidence(name, source));
        }
    }

    private String join(
            String question,
            List<String> strengths,
            List<String> weaknesses,
            List<String> suggestions
    ) {
        return String.join(" ", question, String.join(" ", strengths),
                String.join(" ", weaknesses),
                String.join(" ", suggestions));
    }

    private boolean containsPhrase(String text, String phrase) {
        String normalizedText = " " + key(text) + " ";
        String normalizedPhrase = key(phrase);
        return !normalizedPhrase.isBlank()
                && normalizedText.contains(" " + normalizedPhrase + " ");
    }

    private String key(String value) {
        return value == null
                ? ""
                : value.toLowerCase(Locale.ROOT)
                        .replaceAll("[^\\p{Alnum}+#]+", " ")
                        .trim()
                        .replaceAll("\\s+", " ");
    }

    private String recognizedSkill(
            String evidence,
            List<String> resumeSkills
    ) {
        return consolidatedTopic(evidence, resumeSkills);
    }

    private String consolidatedTopic(
            String evidence,
            List<String> resumeSkills
    ) {
        String normalized = key(evidence);
        if (hasAny(normalized, "hashmap", "hashtable",
                "concurrenthashmap", "java collections",
                "collection framework", "arraylist", "linkedlist",
                "hash set", "iterator", "map performance",
                "null handling in map", "null handling in collection")) {
            return "Java Collections";
        }
        if (hasAny(normalized, "spring boot", "spring framework")) {
            return "Spring Boot";
        }
        if (hasAny(normalized, "react", "jsx", "react hooks")) {
            return "React";
        }
        if (hasAny(normalized, "sql", "query optimization",
                "database query", "database indexing", "sql join")) {
            return "SQL";
        }
        if (hasAny(normalized, "data structure", "linked list",
                "binary tree", "hash table", "stack", "queue")) {
            return "Data Structures";
        }
        if (hasAny(normalized, "algorithm", "sorting algorithm",
                "search algorithm", "time complexity", "big o")) {
            return "Algorithms";
        }
        if (hasAny(normalized, "singleton", "bill pugh",
                "factory pattern", "design pattern")) {
            return "Object-Oriented Design";
        }
        if (hasAny(normalized, "synchronization", "synchronized",
                "concurrency", "thread safety", "multithreading")) {
            return "Concurrency";
        }
        for (String skill : resumeSkills) {
            if (containsPhrase(normalized, skill)) {
                return skill;
            }
        }
        if (hasAny(normalized, "python")) {
            return "Python";
        }
        if (hasAny(normalized, "java")) {
            return "Java";
        }
        return null;
    }

    private boolean hasAny(String text, String... terms) {
        for (String term : terms) {
            if (containsPhrase(text, term)) {
                return true;
            }
        }
        return false;
    }

    private int roleRelevance(String skill, String targetRole) {
        if (targetRole == null || targetRole.isBlank()) {
            return 0;
        }
        String role = key(targetRole);
        if (containsPhrase(role, skill) || containsPhrase(skill, role)) {
            return 2;
        }
        if (hasAny(role, "backend", "back end", "server side")
                && hasAny(key(skill), "java", "python", "spring boot",
                "sql", "data structures", "algorithms")) {
            return 1;
        }
        if (hasAny(role, "frontend", "front end", "front-end")
                && hasAny(key(skill), "react", "javascript", "html", "css")) {
            return 1;
        }
        return 0;
    }

    private Double mean(Double first, Double second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return (first + second) / 2.0;
    }

    private String truncate(String text, int maxLength) {
        String compact = text.trim().replaceAll("\\s+", " ");
        return compact.length() <= maxLength
                ? compact
                : compact.substring(0, maxLength - 3) + "...";
    }

    private int priorityOrder(String priority) {
        return switch (priority) {
            case "Critical" -> 0;
            case "High" -> 1;
            case "Medium" -> 2;
            default -> 3;
        };
    }

    private class SkillAccumulator {
        private final String name;
        private boolean resumeMentioned;
        private double scoreTotal;
        private int scoreCount;
        private final Set<String> strengths = new LinkedHashSet<>();
        private final Set<String> weaknesses = new LinkedHashSet<>();

        private SkillAccumulator(String name) {
            this.name = name;
        }

        private void addScore(Double value) {
            if (value != null) {
                scoreTotal += value;
                scoreCount++;
            }
        }

        private SkillEvidence toEvidence() {
            Integer score = scoreCount == 0
                    ? null
                    : (int) Math.round(scoreTotal / scoreCount * 10.0);
            String evidence = resumeMentioned && score != null
                    ? "RESUME_AND_INTERVIEW"
                    : resumeMentioned
                    ? "RESUME_ONLY"
                    : "INTERVIEW";
            return new SkillEvidence(
                    name,
                    resumeMentioned,
                    score,
                    evidence,
                    List.copyOf(strengths),
                    List.copyOf(weaknesses)
            );
        }
    }

    private class GapAccumulator {
        private final String name;
        private double scoreTotal;
        private int scoreCount;
        private int occurrences;
        private final Set<Long> evaluatedAnswers = new LinkedHashSet<>();
        private final Map<Long, Set<String>> evidenceByAnswer =
                new LinkedHashMap<>();
        private final Map<String, Integer> weaknessCounts =
                new LinkedHashMap<>();
        private final Set<String> questions = new LinkedHashSet<>();
        private final Set<String> suggestions = new LinkedHashSet<>();
        private String referenceAnswer;

        private GapAccumulator(String name) {
            this.name = name;
        }

        private void add(
                Long answerId,
                Double score,
                String weakness,
                String question,
                Collection<String> recommendations,
                String savedReferenceAnswer
        ) {
            if (evaluatedAnswers.add(answerId)) {
                occurrences++;
                if (score != null) {
                    scoreTotal += score;
                    scoreCount++;
                }
            }
            Set<String> answerEvidence = evidenceByAnswer.computeIfAbsent(
                    answerId, ignored -> new LinkedHashSet<>()
            );
            if (answerEvidence.add(weakness)) {
                weaknessCounts.merge(weakness, 1, Integer::sum);
            }
            if (question != null && !question.isBlank()) {
                questions.add(question.trim());
            }
            suggestions.addAll(recommendations);
            if (referenceAnswer == null
                    && savedReferenceAnswer != null
                    && !savedReferenceAnswer.isBlank()) {
                referenceAnswer = savedReferenceAnswer;
            }
        }

        private SkillGap toSkillGap(String targetRole) {
            Double averageScore = scoreCount == 0
                    ? null
                    : scoreTotal / scoreCount;
            Integer score = averageScore == null
                    ? null
                    : (int) Math.round(averageScore * 10.0);
            String priority = priority(averageScore, occurrences);
            String role = targetRole == null || targetRole.isBlank()
                    ? "your selected role"
                    : targetRole;

            List<String> topics = suggestions.isEmpty()
                    ? List.of("Review the core principles of " + name,
                            "Practice explaining when and why " + name
                                    + " is used")
                    : List.copyOf(suggestions);
            List<String> exercises = questions.isEmpty()
                    ? List.of("Explain " + name
                            + " in your own words, then apply it in a small "
                            + "example relevant to " + role + ".")
                    : questions.stream()
                            .limit(2)
                            .map(question -> "Re-answer this evaluated "
                                    + "interview question: " + question)
                            .toList();

            List<String> interviewEvidence = new ArrayList<>();
            weaknessCounts.forEach((weakness, count) -> {
                for (int index = 0; index < count; index++) {
                    interviewEvidence.add(weakness);
                }
            });

            return new SkillGap(
                    name,
                    "INTERVIEW_EVALUATION",
                    priority,
                    score,
                    "A completed interview evaluation identified this "
                            + "concept among the points that were missing "
                            + "from an answer.",
                    "This concept was tested in an interview for " + role
                            + "; being able to explain it supports interview "
                            + "readiness for that role.",
                    topics,
                    exercises,
                    List.of("Review the concept and saved feedback",
                            "Practice the suggested topics",
                            "Apply the concept in a small role-relevant "
                                    + "example",
                            "Revisit the evaluated question"),
                    List.copyOf(interviewEvidence),
                    referenceAnswer
            );
        }

        private String priority(Double score, int occurrences) {
            if (score == null) {
                return "Medium";
            }
            if (score <= 3.0 || (occurrences >= 2 && score <= 5.5)) {
                return "Critical";
            }
            if (score <= 5.5) {
                return "High";
            }
            if (score <= 7.5) {
                return "Medium";
            }
            return "Low";
        }
    }

    private static class InvalidSavedAnalysisException
            extends RuntimeException {
    }
}
