package com.csit321g3.tres.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "diagnostic_results")
public class DiagnosticResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "result_id")
    private Integer resultId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @Column(name = "total_score")
    private java.math.BigDecimal totalScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_status")
    private EvaluationStatus evaluationStatus;

    public DiagnosticResult() {}

    public Integer getResultId() { return resultId; }
    public void setResultId(Integer value) { this.resultId = value; }
    public AssessmentAttempt getAttempt() { return attempt; }
    public void setAttempt(AssessmentAttempt value) { this.attempt = value; }
    public java.math.BigDecimal getTotalScore() { return totalScore; }
    public void setTotalScore(java.math.BigDecimal value) { this.totalScore = value; }
    public EvaluationStatus getEvaluationStatus() { return evaluationStatus; }
    public void setEvaluationStatus(EvaluationStatus value) { this.evaluationStatus = value; }
}
