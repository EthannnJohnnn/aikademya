package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.CompetencyResultResponse;
import com.csit321g3.tres.dto.DiagnosticResultSummaryResponse;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.AssessmentAttemptRepository;
import com.csit321g3.tres.repository.CompetencyRepository;
import com.csit321g3.tres.repository.CompetencyScoreRepository;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.repository.QuestionRepository;
import com.csit321g3.tres.repository.ResponseRepository;
import com.csit321g3.tres.repository.UserRoleRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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

    public DiagnosticEvaluationService(AssessmentAttemptRepository attemptRepository,
            QuestionRepository questionRepository, ResponseRepository responseRepository,
            CompetencyRepository competencyRepository, DiagnosticResultRepository resultRepository,
            CompetencyScoreRepository scoreRepository, UserRoleRepository userRoleRepository) {
        this.attemptRepository = attemptRepository;
        this.questionRepository = questionRepository;
        this.responseRepository = responseRepository;
        this.competencyRepository = competencyRepository;
        this.resultRepository = resultRepository;
        this.scoreRepository = scoreRepository;
        this.userRoleRepository = userRoleRepository;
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
        return toSummary(result);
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
