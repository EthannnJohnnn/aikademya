package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.QuestionType;
import java.util.List;

public record AdminQuestionResponse(
        Integer id,
        Integer assessmentId,
        Integer competencyId,
        QuestionType questionType,
        String prompt,
        List<AdminQuestionChoiceResponse> choices) {
}
