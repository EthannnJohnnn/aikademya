package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.CompetencyResultResponse;
import com.csit321g3.tres.dto.DiagnosticResultSummaryResponse;
import com.csit321g3.tres.dto.TeacherDiagnosticHistoryItem;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.CompetencyModuleRepository;
import com.csit321g3.tres.repository.CompetencyRepository;
import com.csit321g3.tres.repository.CompetencyScoreRepository;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.repository.LearningPathwayRepository;
import com.csit321g3.tres.repository.PathwayModuleRepository;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DiagnosticEvaluationService {
    private final AssessmentAttemptRepository attemptRepository;
    private final QuestionRepository questionRepository;
    private final ResponseRepository responseRepository;
    private final CompetencyRepository competencyRepository;
    private final DiagnosticResultRepository resultRepository;
    private final CompetencyScoreRepository scoreRepository;
    private final UserRoleRepository userRoleRepository;
    private final CompetencyModuleRepository competencyModuleRepository;
    private final LearningPathwayRepository learningPathwayRepository;
    private final PathwayModuleRepository pathwayModuleRepository;

    public DiagnosticEvaluationService(AssessmentAttemptRepository attemptRepository,
            QuestionRepository questionRepository, ResponseRepository responseRepository,
            CompetencyRepository competencyRepository, DiagnosticResultRepository resultRepository,
            CompetencyScoreRepository scoreRepository, UserRoleRepository userRoleRepository,
            CompetencyModuleRepository competencyModuleRepository,
            LearningPathwayRepository learningPathwayRepository,
            PathwayModuleRepository pathwayModuleRepository) {
        this.attemptRepository = attemptRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.competencyRepository = competencyRepository;
        this.resultRepository = resultRepository;
        this.scoreRepository = scoreRepository;
        this.userRoleRepository = userRoleRepository;
        this.competencyModuleRepository = competencyModuleRepository;
        this.learningPathwayRepository = learningPathwayRepository;
        this.pathwayModuleRepository = pathwayModuleRepository;
    }

    @Transactional
    public DiagnosticResultSummaryResponse evaluateAttempt(Integer attemptId, Integer currentUserId) {
        requireTeacher(currentUserId);
        AssessmentAttempt attempt = attemptRepository.findByIdForEvaluation(attemptId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment attempt not found"));
        if (!Objects.equals(attempt.getUser().getUserId(), currentUserId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment attempt not found");
        }

        DiagnosticResult existing = resultRepository.findByAttempt_AttemptId(attemptId).orElse(null);
        if (existing != null) {
            if (existing.getEvaluationStatus() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A legacy result exists without rubric-based competency evaluation");
            }
            return toSummary(existing);
        }
        if (resultRepository.existsByAttempt_User_UserIdAndAttempt_Assessment_AssessmentId(
                currentUserId, attempt.getAssessment().getAssessmentId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You have already completed this diagnostic assessment");
        }

        List<Question> questions = questionRepository.findByAssessment_AssessmentIdOrderByQuestionIdAsc(
                attempt.getAssessment().getAssessmentId());
        List<Response> responses = responseRepository.findByAttempt_AttemptId(attemptId);
        if (questions.isEmpty() || responses.size() != questions.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A complete questionnaire submission is required before evaluation");
        }
        Map<Integer, Response> responseByQuestion = new HashMap<>();
        for (Response response : responses) {
            if (response.getChoice() == null || responseByQuestion.put(response.getQuestion().getQuestionId(), response) != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Submitted responses are incomplete or inconsistent");
            }
        }

        Map<Integer, Aggregate> aggregates = new HashMap<>();
        for (Question question : questions) {
            Response response = responseByQuestion.get(question.getQuestionId());
            if (response == null || !Objects.equals(response.getChoice().getQuestion().getQuestionId(), question.getQuestionId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Submitted responses do not match the assessment questions");
            }
            Competency competency = competencyRepository.findById(question.getCompetencyId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.CONFLICT,
                            "An assessment question references a missing competency"));
            Aggregate aggregate = aggregates.computeIfAbsent(competency.getCompetencyId(), ignored -> new Aggregate(competency));

            if (question.getQuestionType() == QuestionType.SCENARIO) {
                aggregate.unevaluatedScenarioResponses++;
                continue;
            }

            List<QuestionChoice> choices = question.getChoices();
            boolean hasCompleteRubric = choices.size() >= 2
                    && choices.stream().allMatch(choice -> choice.getRubricPoints() != null);
            BigDecimal maximum = choices.stream().map(QuestionChoice::getRubricPoints)
                    .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
            BigDecimal awarded = response.getChoice().getRubricPoints();
            if (!hasCompleteRubric || maximum.signum() <= 0 || awarded == null) {
                aggregate.unevaluatedStandardQuestions++;
                continue;
            }
            aggregate.earnedPoints = aggregate.earnedPoints.add(awarded);
            aggregate.maximumPoints = aggregate.maximumPoints.add(maximum);
            aggregate.evaluatedStandardQuestions++;
        }

        List<CompetencyScore> competencyScores = new ArrayList<>();
        List<BigDecimal> evaluatedScores = new ArrayList<>();
        int unevaluatedCount = 0;
        for (Aggregate aggregate : aggregates.values()) {
            CompetencyScore score = new CompetencyScore();
            score.setResult(null);
            score.setCompetency(aggregate.competency);
            score.setEvaluatedStandardQuestionCount(aggregate.evaluatedStandardQuestions);
            score.setUnevaluatedScenarioResponseCount(aggregate.unevaluatedScenarioResponses);
            score.setUnevaluatedStandardQuestionCount(aggregate.unevaluatedStandardQuestions);

            if (aggregate.maximumPoints.signum() > 0) {
                BigDecimal value = aggregate.earnedPoints.multiply(BigDecimal.valueOf(100))
                        .divide(aggregate.maximumPoints, 1, RoundingMode.HALF_UP);
                score.setScoreValue(value);
                score.setLevel(CompetencyLevel.fromScore(value));
                evaluatedScores.add(value);
            }
            unevaluatedCount += aggregate.unevaluatedScenarioResponses + aggregate.unevaluatedStandardQuestions;
            competencyScores.add(score);
        }

        BigDecimal overall = evaluatedScores.isEmpty() ? null : evaluatedScores.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(evaluatedScores.size()), 1, RoundingMode.HALF_UP);
        EvaluationStatus status = evaluatedScores.isEmpty() ? EvaluationStatus.NOT_EVALUATED
                : unevaluatedCount > 0 ? EvaluationStatus.PARTIAL : EvaluationStatus.COMPLETE;

        DiagnosticResult result = new DiagnosticResult();
        result.setAttempt(attempt);
        result.setTotalScore(overall);
        result.setEvaluationStatus(status);
        result = resultRepository.save(result);
        for (CompetencyScore score : competencyScores) score.setResult(result);
        scoreRepository.saveAll(competencyScores);
        generatePersonalizedPathway(result, competencyScores);
        return toSummary(result);
    }

    private void generatePersonalizedPathway(DiagnosticResult result, List<CompetencyScore> competencyScores) {
        User teacher = result.getAttempt().getUser();
        if (!learningPathwayRepository
                .findAllByUser_UserIdAndResult_ResultIdOrderByPathwayIdAsc(teacher.getUserId(), result.getResultId())
                .isEmpty()) {
            return;
        }

        List<CompetencyScore> scored = competencyScores.stream()
                .filter(score -> score.getScoreValue() != null && score.getLevel() != null)
                .sorted(Comparator.comparing(CompetencyScore::getScoreValue)
                        .thenComparing(score -> score.getCompetency().getCompetencyId()))
                .toList();
        if (scored.isEmpty()) {
            return;
        }

        // Prioritize improvement and developing competencies; if all are strengths, build a full enrichment sequence.
        List<CompetencyScore> prioritized = scored.stream()
                .filter(score -> score.getLevel() == CompetencyLevel.IMPROVEMENT
                        || score.getLevel() == CompetencyLevel.DEVELOPING)
                .toList();
        List<CompetencyScore> targetCompetencies = prioritized.isEmpty() ? scored : prioritized;

        Map<Long, LearningModule> orderedModules = new LinkedHashMap<>();
        for (CompetencyScore score : targetCompetencies) {
            List<CompetencyModule> mappings = competencyModuleRepository
                    .findByCompetencyCompetencyIdOrderByDisplayOrderAscModuleIdAsc(
                            score.getCompetency().getCompetencyId());
            for (CompetencyModule mapping : mappings) {
                orderedModules.putIfAbsent(mapping.getModule().getId(), mapping.getModule());
            }
        }
        if (orderedModules.isEmpty()) {
            return;
        }

        LearningPathway pathway = new LearningPathway();
        pathway.setUser(teacher);
        pathway.setResult(result);
        pathway = learningPathwayRepository.save(pathway);

        int sequence = 1;
        List<PathwayModule> assigned = new ArrayList<>();
        for (LearningModule module : orderedModules.values()) {
            PathwayModule row = new PathwayModule();
            row.setPathway(pathway);
            row.setModule(module);
            row.setSequenceNumber(sequence++);
            assigned.add(row);
        }
        pathwayModuleRepository.saveAll(assigned);
    }

    @Transactional(readOnly = true)
    public List<TeacherDiagnosticHistoryItem> getMyResults(Integer currentUserId) {
        requireTeacher(currentUserId);
        Map<Integer, TeacherDiagnosticHistoryItem> latestByAssessment = new LinkedHashMap<>();
        for (DiagnosticResult result : resultRepository.findByAttempt_User_UserIdOrderByResultIdDesc(currentUserId)) {
            AssessmentAttempt attempt = result.getAttempt();
            if (attempt == null || attempt.getAssessment() == null) continue;
            Integer assessmentId = attempt.getAssessment().getAssessmentId();
            latestByAssessment.putIfAbsent(assessmentId, new TeacherDiagnosticHistoryItem(
                    result.getResultId(),
                    attempt.getAttemptId(),
                    assessmentId,
                    attempt.getAssessment().getTitle(),
                    result.getTotalScore(),
                    result.getEvaluationStatus() == null ? EvaluationStatus.NOT_EVALUATED : result.getEvaluationStatus()));
        }
        return List.copyOf(latestByAssessment.values());
    }

    @Transactional(readOnly = true)
    public DiagnosticResultSummaryResponse getSummary(Integer resultId, Integer currentUserId) {
        requireTeacher(currentUserId);
        DiagnosticResult result = resultRepository.findById(resultId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Diagnostic result not found"));
        if (!Objects.equals(result.getAttempt().getUser().getUserId(), currentUserId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Diagnostic result not found");
        }
        if (result.getEvaluationStatus() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This legacy result has not been evaluated with the approved rubric");
        }
        return toSummary(result);
    }

    private DiagnosticResultSummaryResponse toSummary(DiagnosticResult result) {
        List<CompetencyResultResponse> competencies = scoreRepository
                .findByResult_ResultIdOrderByCompetency_CompetencyId(result.getResultId()).stream()
                .map(score -> new CompetencyResultResponse(
                        score.getCompetency().getCompetencyId(), score.getCompetency().getName(),
                        score.getScoreValue(), score.getLevel(), zero(score.getEvaluatedStandardQuestionCount()),
                        zero(score.getUnevaluatedScenarioResponseCount()), zero(score.getUnevaluatedStandardQuestionCount())))
                .toList();
        return new DiagnosticResultSummaryResponse(result.getResultId(),
                result.getAttempt().getAssessment().getAssessmentId(),
                result.getAttempt().getAssessment().getTitle(),
                result.getEvaluationStatus() == null ? EvaluationStatus.NOT_EVALUATED : result.getEvaluationStatus(),
                result.getTotalScore(), competencies);
    }

    private static int zero(Integer value) { return value == null ? 0 : value; }

    private void requireTeacher(Integer userId) {
        boolean teacher = userRoleRepository.findByUserUserId(userId).stream()
                .anyMatch(link -> Role.TEACHER.equalsIgnoreCase(link.getRole().getRoleName()));
        if (!teacher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher role is required");
        }
    }

    private static final class Aggregate {
        private final Competency competency;
        private BigDecimal earnedPoints = BigDecimal.ZERO;
        private BigDecimal maximumPoints = BigDecimal.ZERO;
        private int evaluatedStandardQuestions;
        private int unevaluatedScenarioResponses;
        private int unevaluatedStandardQuestions;

        private Aggregate(Competency competency) { this.competency = competency; }
    }
}
