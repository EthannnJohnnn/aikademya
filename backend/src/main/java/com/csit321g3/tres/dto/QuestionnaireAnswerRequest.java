package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotNull;

public record QuestionnaireAnswerRequest(
        @NotNull Integer questionId,
        @NotNull Integer choiceId) {
}
