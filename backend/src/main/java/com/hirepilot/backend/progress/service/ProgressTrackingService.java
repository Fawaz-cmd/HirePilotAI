package com.hirepilot.backend.progress.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Milestone;
import com.hirepilot.backend.careerroadmap.dto.CareerRoadmapResponse.Phase;
import com.hirepilot.backend.careerroadmap.entity.CareerRoadmap;
import com.hirepilot.backend.careerroadmap.repository.CareerRoadmapRepository;
import com.hirepilot.backend.interview.entity.InterviewAnswer;
import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import com.hirepilot.backend.interview.entity.InterviewSession;
import com.hirepilot.backend.interview.repository.InterviewAnswerRepository;
import com.hirepilot.backend.interview.repository.InterviewEvaluationRepository;
import com.hirepilot.backend.interview.repository.InterviewSessionRepository;
import com.hirepilot.backend.preparation.dto.PreparationHubResponse;
import com.hirepilot.backend.preparation.entity.PreparationProgress;
import com.hirepilot.backend.preparation.repository.PreparationProgressRepository;
import com.hirepilot.backend.preparation.service.PreparationHubService;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.ImprovementArea;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.InterviewPerformance;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.InterviewProgress;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.PreparationModuleProgress;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.RecentActivity;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.ResumeInfo;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.ResumeProgress;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.RoadmapProgress;
import com.hirepilot.backend.progress.dto.ProgressTrackingResponse.SkillGapProgress;
import com.hirepilot.backend.resume.entity.Resume;
import com.hirepilot.backend.resume.entity.ResumeAnalysis;
import com.hirepilot.backend.resume.repository.ResumeAnalysisRepository;
import com.hirepilot.backend.resume.repository.ResumeRepository;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillEvidence;
import com.hirepilot.backend.skillgap.dto.SkillGapAnalysisResponse.SkillGap;
import com.hirepilot.backend.skillgap.service.SkillGapAnalysisService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ProgressTrackingService {

    private static final TypeReference<List<Phase>> PHASE_LIST_TYPE =
            new TypeReference<>() {
            };
    private static final String COMPLETED = "COMPLETED";
    private static final double MAX_INTERVIEW_SCORE = 10.0;
    private static final int RECENT_ACTIVITY_LIMIT = 8;
    private static final int RECENT_INTERVIEW_LIMIT = 3;

    private final ResumeRepository resumeRepository;
    private final ResumeAnalysisRepository resumeAnalysisRepository;
    private final InterviewSessionRepository interviewSessionRepository;
    private final InterviewAnswerRepository interviewAnswerRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final SkillGapAnalysisService skillGapAnalysisService;
    private final CareerRoadmapRepository careerRoadmapRepository;
    private final PreparationHubService preparationHubService;
    private final PreparationProgressRepository preparationProgressRepository;
    private final ObjectMapper objectMapper;

    public ProgressTrackingService(
            ResumeRepository resumeRepository,
            ResumeAnalysisRepository resumeAnalysisRepository,
            InterviewSessionRepository interviewSessionRepository,
            InterviewAnswerRepository interviewAnswerRepository,
            InterviewEvaluationRepository interviewEvaluationRepository,
            SkillGapAnalysisService skillGapAnalysisService,
            CareerRoadmapRepository careerRoadmapRepository,
            PreparationHubService preparationHubService,
            PreparationProgressRepository preparationProgressRepository,
            ObjectMapper objectMapper
    ) {
        this.resumeRepository = resumeRepository;
        this.resumeAnalysisRepository = resumeAnalysisRepository;
        this.interviewSessionRepository = interviewSessionRepository;
        this.interviewAnswerRepository = interviewAnswerRepository;
        this.interviewEvaluationRepository = interviewEvaluationRepository;
        this.skillGapAnalysisService = skillGapAnalysisService;
        this.careerRoadmapRepository = careerRoadmapRepository;
        this.preparationHubService = preparationHubService;
        this.preparationProgressRepository = preparationProgressRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ProgressTrackingResponse getProgress(Long userId) {
        List<Resume> resumes =
                resumeRepository.findByUserIdOrderByUploadTimestampDesc(userId);
        List<Long> resumeIds = resumes.stream()
                .map(Resume::getId)
                .filter(id -> id != null)
                .toList();
        List<ResumeAnalysis> analyses = resumeIds.isEmpty()
                ? List.of()
                : resumeAnalysisRepository.findByResumeIdIn(resumeIds);
        ResumeProgress resumeProgress = resumeProgress(resumes, analyses);

        InterviewData interviewData = interviewProgress(userId);
        SkillGapAnalysisResponse skillGapData = availableSkillGap(userId);
        SkillGapProgress skillGapProgress = skillGapProgress(skillGapData);
        CareerRoadmap roadmap = careerRoadmapRepository.findByUserId(userId)
                .orElse(null);
        RoadmapProgress roadmapProgress = roadmapProgress(roadmap);
        PreparationHubResponse preparationData =
                availablePreparationHub(userId, skillGapData != null);
        PreparationModuleProgress preparationProgress =
                preparationProgress(preparationData);
        List<PreparationProgress> savedTopicProgress =
                preparationProgressRepository.findByUserId(userId);

        List<RecentActivity> recentActivities = recentActivities(
                resumeProgress.latestAnalyzedResume(),
                interviewData.sessions(),
                savedTopicProgress,
                roadmap,
                roadmapProgress
        );
        List<Integer> measures = overallMeasures(
                resumeProgress,
                interviewData.progress(),
                skillGapProgress,
                roadmapProgress,
                preparationProgress
        );
        Integer overall = measures.isEmpty()
                ? null
                : (int) Math.round(
                        measures.stream().mapToInt(Integer::intValue)
                                .average().orElseThrow()
                );

        return new ProgressTrackingResponse(
                overall,
                measures.size(),
                resumeProgress,
                interviewData.progress(),
                skillGapProgress,
                roadmapProgress,
                preparationProgress,
                recentActivities
        );
    }

    private ResumeProgress resumeProgress(
            List<Resume> resumes,
            List<ResumeAnalysis> analyses
    ) {
        Resume latestUpload = resumes.stream().findFirst().orElse(null);
        if (latestUpload == null) {
            return new ResumeProgress(false, false, null, null);
        }

        java.util.Map<Long, Resume> resumesById = resumes.stream()
                .filter(resume -> resume.getId() != null)
                .collect(java.util.stream.Collectors.toMap(
                        Resume::getId, resume -> resume
                ));
        java.util.Map<Long, ResumeAnalysis> analysesByResumeId =
                analyses.stream().collect(java.util.stream.Collectors.toMap(
                        ResumeAnalysis::getResumeId, analysis -> analysis
                ));
        ResumeAnalysis latestUploadAnalysis =
                analysesByResumeId.get(latestUpload.getId());
        ResumeAnalysis mostRecentAnalysis = analyses.stream()
                .max(Comparator.comparing(
                        this::analysisTimestamp,
                        Comparator.nullsFirst(Comparator.naturalOrder())
                ))
                .orElse(null);
        Resume analyzedResume = mostRecentAnalysis == null
                ? null
                : resumesById.get(mostRecentAnalysis.getResumeId());

        return new ResumeProgress(
                true,
                mostRecentAnalysis != null,
                resumeInfo(latestUpload, latestUploadAnalysis),
                analyzedResume == null
                        ? null
                        : resumeInfo(analyzedResume, mostRecentAnalysis)
        );
    }

    private ResumeInfo resumeInfo(Resume resume, ResumeAnalysis analysis) {
        return new ResumeInfo(
                resume.getOriginalFilename(),
                analysis == null
                        ? resume.getProcessingStatus()
                        : COMPLETED,
                analysis == null ? null : analysis.getResumeScore(),
                resume.getUploadTimestamp(),
                analysisTimestamp(analysis)
        );
    }

    private LocalDateTime analysisTimestamp(ResumeAnalysis analysis) {
        if (analysis == null) {
            return null;
        }
        return analysis.getUpdatedAt() == null
                ? analysis.getCreatedAt()
                : analysis.getUpdatedAt();
    }

    private InterviewData interviewProgress(Long userId) {
        List<InterviewSession> sessions =
                interviewSessionRepository.findAllByUserId(userId);
        List<Long> sessionIds = sessions.stream()
                .map(InterviewSession::getId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        List<InterviewAnswer> answers = sessionIds.isEmpty()
                ? List.of()
                : interviewAnswerRepository.findAllBySessionIdIn(sessionIds);
        List<Long> answerIds = answers.stream()
                .map(InterviewAnswer::getId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        List<InterviewEvaluation> evaluations = answerIds.isEmpty()
                ? List.of()
                : interviewEvaluationRepository
                        .findAllByAnswerIdInAndStatus(answerIds, COMPLETED);

        List<Double> scores = evaluations.stream()
                .map(InterviewEvaluation::getScore)
                .filter(this::isValidInterviewScore)
                .toList();
        Double averageScore = scores.isEmpty()
                ? null
                : scores.stream().mapToDouble(Double::doubleValue)
                        .average().orElseThrow();
        int completedSessions = (int) sessions.stream()
                .filter(this::isCompletedInterviewSession)
                .count();
        List<InterviewPerformance> recentPerformance = sessions.stream()
                .filter(this::isCompletedInterviewSession)
                .sorted(Comparator.comparing(
                        InterviewSession::getCompletedAt
                ).reversed())
                .limit(RECENT_INTERVIEW_LIMIT)
                .map(session -> new InterviewPerformance(
                        session.getTargetRole(),
                        session.getOverallScore(),
                        session.getCompletedAt()
                ))
                .toList();

        return new InterviewData(
                new InterviewProgress(
                        completedSessions,
                        sessions.size(),
                        evaluations.size(),
                        averageScore,
                        recentPerformance
                ),
                sessions
        );
    }

    private boolean isCompletedInterviewSession(InterviewSession session) {
        return COMPLETED.equals(session.getStatus())
                && session.getCompletedAt() != null;
    }

    private boolean isValidInterviewScore(Double score) {
        return score != null
                && Double.isFinite(score)
                && score >= 0
                && score <= MAX_INTERVIEW_SCORE;
    }

    private SkillGapAnalysisResponse availableSkillGap(Long userId) {
        try {
            return skillGapAnalysisService.analyze(userId);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value()
                    == HttpStatus.NOT_FOUND.value()) {
                return null;
            }
            throw exception;
        }
    }

    private SkillGapProgress skillGapProgress(
            SkillGapAnalysisResponse analysis
    ) {
        if (analysis == null) {
            return null;
        }
        List<String> identifiedSkills = analysis.identifiedSkills() == null
                ? List.of()
                : analysis.identifiedSkills().stream()
                        .filter(skill -> skill != null && skill.name() != null)
                        .map(SkillEvidence::name)
                        .distinct()
                        .toList();
        List<String> strongSkills = analysis.strongSkills() == null
                ? List.of()
                : analysis.strongSkills().stream()
                        .filter(skill -> skill != null && skill.name() != null)
                        .map(skill -> skill.name())
                        .distinct()
                        .toList();
        List<ImprovementArea> improvementAreas =
                analysis.skillsRequiringImprovement() == null
                        ? List.of()
                        : analysis.skillsRequiringImprovement().stream()
                                .filter(gap -> gap != null && gap.name() != null)
                                .map(this::improvementArea)
                                .toList();
        return new SkillGapProgress(
                analysis.readinessScore(),
                identifiedSkills,
                strongSkills,
                improvementAreas
        );
    }

    private ImprovementArea improvementArea(SkillGap gap) {
        return new ImprovementArea(gap.name(), gap.priority());
    }

    private CareerRoadmapData roadmapData(CareerRoadmap roadmap) {
        if (roadmap == null) {
            return new CareerRoadmapData(null, 0, 0, null);
        }
        List<Phase> phases = readPhases(roadmap.getRoadmapData());
        int total = 0;
        int completed = 0;
        String nextMilestone = null;
        for (Phase phase : phases) {
            if (phase == null || phase.milestones() == null) {
                continue;
            }
            for (Milestone milestone : phase.milestones()) {
                if (milestone == null) {
                    continue;
                }
                total++;
                if (milestone.completed()) {
                    completed++;
                } else if (nextMilestone == null) {
                    nextMilestone = milestone.title();
                }
            }
        }
        Integer percentage = total == 0
                ? null
                : (int) Math.round(completed * 100.0 / total);
        return new CareerRoadmapData(
                new RoadmapProgress(
                        completed, total, percentage, nextMilestone
                ),
                completed,
                total,
                nextMilestone
        );
    }

    private RoadmapProgress roadmapProgress(CareerRoadmap roadmap) {
        return roadmapData(roadmap).progress();
    }

    private List<Phase> readPhases(String data) {
        try {
            List<Phase> phases = objectMapper.readValue(
                    data, PHASE_LIST_TYPE
            );
            if (phases == null) {
                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Saved career roadmap data is invalid."
                );
            }
            return phases;
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Saved career roadmap data is invalid.",
                    exception
            );
        }
    }

    private PreparationHubResponse availablePreparationHub(
            Long userId,
            boolean skillGapAvailable
    ) {
        if (!skillGapAvailable) {
            return null;
        }
        try {
            return preparationHubService.getHub(userId);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode().value()
                    == HttpStatus.NOT_FOUND.value()) {
                return null;
            }
            throw exception;
        }
    }

    private PreparationModuleProgress preparationProgress(
            PreparationHubResponse preparation
    ) {
        if (preparation == null) {
            return null;
        }
        int total = preparation.totalTopics();
        int completed = preparation.completedTopics();
        Integer percentage = total == 0
                ? null
                : preparation.completionPercentage();
        return new PreparationModuleProgress(
                completed,
                total,
                Math.max(0, total - completed),
                percentage
        );
    }

    private List<Integer> overallMeasures(
            ResumeProgress resume,
            InterviewProgress interview,
            SkillGapProgress skillGap,
            RoadmapProgress roadmap,
            PreparationModuleProgress preparation
    ) {
        List<Integer> measures = new ArrayList<>();
        if (resume.latestUploadedResume() != null) {
            measures.add(
                    resume.latestUploadedResume().analyzedAt() == null
                            ? 0
                            : 100
            );
        }
        addInterviewScoreMeasure(
                measures, interview.averageEvaluationScore()
        );
        if (skillGap != null) {
            addPercentageMeasure(measures, skillGap.readinessScore());
        }
        if (roadmap != null) {
            addPercentageMeasure(measures, roadmap.completionPercentage());
        }
        if (preparation != null) {
            addPercentageMeasure(
                    measures, preparation.completionPercentage()
            );
        }
        return measures;
    }

    private void addInterviewScoreMeasure(
            List<Integer> measures,
            Double score
    ) {
        if (isValidInterviewScore(score)) {
            measures.add((int) Math.round(score * 100 / MAX_INTERVIEW_SCORE));
        }
    }

    private void addPercentageMeasure(
            List<Integer> measures,
            Number value
    ) {
        if (value == null) {
            return;
        }
        double percentage = value.doubleValue();
        if (Double.isFinite(percentage)
                && percentage >= 0
                && percentage <= 100) {
            measures.add((int) Math.round(percentage));
        }
    }

    private List<RecentActivity> recentActivities(
            ResumeInfo latestAnalyzedResume,
            List<InterviewSession> sessions,
            List<PreparationProgress> topicProgress,
            CareerRoadmap roadmap,
            RoadmapProgress roadmapProgress
    ) {
        List<RecentActivity> activities = new ArrayList<>();
        if (latestAnalyzedResume != null
                && latestAnalyzedResume.analyzedAt() != null) {
            activities.add(new RecentActivity(
                    "resume",
                    "Resume analyzed",
                    latestAnalyzedResume.fileName(),
                    latestAnalyzedResume.analyzedAt()
            ));
        }
        sessions.stream()
                .filter(this::isCompletedInterviewSession)
                .forEach(session -> activities.add(new RecentActivity(
                        "interview",
                        "Interview completed",
                        session.getTargetRole(),
                        session.getCompletedAt()
                )));
        topicProgress.stream()
                .filter(progress -> Boolean.TRUE.equals(
                                progress.getCompleted())
                        && progress.getUpdatedAt() != null)
                .forEach(progress -> activities.add(new RecentActivity(
                        "learning",
                        "Learning topic completed",
                        progress.getTopicName(),
                        progress.getUpdatedAt()
                )));
        if (roadmap != null && roadmap.getUpdatedAt() != null) {
            String detail = roadmapProgress == null
                    ? null
                    : roadmapProgress.completedMilestones()
                            + " of "
                            + roadmapProgress.totalMilestones()
                            + " milestones complete";
            activities.add(new RecentActivity(
                    "roadmap",
                    "Career roadmap updated",
                    detail,
                    roadmap.getUpdatedAt()
            ));
        }
        return activities.stream()
                .sorted(Comparator.comparing(
                        RecentActivity::occurredAt
                ).reversed())
                .limit(RECENT_ACTIVITY_LIMIT)
                .toList();
    }

    private record InterviewData(
            InterviewProgress progress,
            List<InterviewSession> sessions
    ) {
    }

    private record CareerRoadmapData(
            RoadmapProgress progress,
            int completedMilestones,
            int totalMilestones,
            String nextMilestone
    ) {
    }
}
