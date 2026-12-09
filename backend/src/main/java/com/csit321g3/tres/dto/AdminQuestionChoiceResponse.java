package com.csit321g3.tres.dto;

import java.math.BigDecimal;

public record AdminQuestionChoiceResponse(
        Integer id,
        String label,
        Integer position,
        BigDecimal rubricPoints) {
}
