package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.EvaluationStatus;
import java.math.BigDecimal;
import java.util.List;

public record DiagnosticResultSummaryResponse(
        Integer resultId,
        Integer assessmentId,
        String assessmentTitle,
        EvaluationStatus evaluationStatus,
        BigDecimal overallScore,
        List<CompetencyResultResponse> competencies) {
}
