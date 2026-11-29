package com.csit321g3.tres.dto;

import java.util.List;

public record QuestionnaireQuestionResponse(
        Integer questionId,
        Integer assessmentId,
        Integer competencyId,
        String prompt,
        List<QuestionChoiceResponse> choices) {
}
