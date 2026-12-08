package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.CompetencyLevel;
import java.math.BigDecimal;

public record CompetencyResultResponse(
        Integer competencyId,
        String name,
        BigDecimal score,
        CompetencyLevel level,
        int evaluatedStandardQuestionCount,
        int unevaluatedScenarioResponseCount,
        int unevaluatedStandardQuestionCount) {
}
