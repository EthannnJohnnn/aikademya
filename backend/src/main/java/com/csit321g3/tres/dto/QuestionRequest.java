package com.csit321g3.tres.dto;

import jakarta.validation.constraints.*;
import com.csit321g3.tres.entity.QuestionType;
import java.math.BigDecimal;
import java.util.List;

public record QuestionRequest(
        @NotNull(message = "Assessment ID is required") Integer assessmentId,
        @NotNull(message = "Competency ID is required") @Min(1) Integer competencyId,
        @Size(max = 2000) String prompt,
        @Size(min = 2, max = 6) List<@NotBlank @Size(max = 300) String> choices,
        QuestionType questionType,
        @Size(min = 2, max = 6) List<@DecimalMin("0.0") BigDecimal> choicePoints) {
}
