package com.csit321g3.tres.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "competency_scores")
public class CompetencyScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "score_id")
    private Integer scoreId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "result_id", nullable = false)
    private DiagnosticResult result;

    @ManyToOne(optional = false)
    @JoinColumn(name = "competency_id", nullable = false)
    private Competency competency;

    @Column(name = "score_value", precision = 5, scale = 1)
    private BigDecimal scoreValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "level")
    private CompetencyLevel level;

    @Column(name = "evaluated_standard_question_count")
    private Integer evaluatedStandardQuestionCount;

    @Column(name = "unevaluated_scenario_response_count")
    private Integer unevaluatedScenarioResponseCount;

    @Column(name = "unevaluated_standard_question_count")
    private Integer unevaluatedStandardQuestionCount;

    public CompetencyScore() {}

    public Integer getScoreId() {
        return scoreId;
    }

    public void setScoreId(Integer scoreId) {
        this.scoreId = scoreId;
    }

    public DiagnosticResult getResult() {
        return result;
    }

    public void setResult(DiagnosticResult result) {
        this.result = result;
    }

    public Competency getCompetency() {
        return competency;
    }

    public void setCompetency(Competency competency) {
        this.competency = competency;
    }

    public BigDecimal getScoreValue() { return scoreValue; }
    public void setScoreValue(BigDecimal scoreValue) { this.scoreValue = scoreValue; }
    public CompetencyLevel getLevel() { return level; }
    public void setLevel(CompetencyLevel level) { this.level = level; }
    public Integer getEvaluatedStandardQuestionCount() { return evaluatedStandardQuestionCount; }
    public void setEvaluatedStandardQuestionCount(Integer value) { this.evaluatedStandardQuestionCount = value; }
    public Integer getUnevaluatedScenarioResponseCount() { return unevaluatedScenarioResponseCount; }
    public void setUnevaluatedScenarioResponseCount(Integer value) { this.unevaluatedScenarioResponseCount = value; }
    public Integer getUnevaluatedStandardQuestionCount() { return unevaluatedStandardQuestionCount; }
    public void setUnevaluatedStandardQuestionCount(Integer value) { this.unevaluatedStandardQuestionCount = value; }
}
