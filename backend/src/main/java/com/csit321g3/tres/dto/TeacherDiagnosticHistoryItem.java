package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.EvaluationStatus;
import java.math.BigDecimal;

public record TeacherDiagnosticHistoryItem(
        Integer resultId,
        Integer attemptId,
        Integer assessmentId,
        String assessmentTitle,
        BigDecimal overallScore,
        EvaluationStatus evaluationStatus) {}
