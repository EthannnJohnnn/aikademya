package com.csit321g3.tres.entity;

import java.math.BigDecimal;

public enum CompetencyLevel {
    IMPROVEMENT,
    DEVELOPING,
    STRENGTH;

    public static CompetencyLevel fromScore(BigDecimal score) {
        if (score == null) return null;
        if (score.compareTo(BigDecimal.valueOf(60)) < 0) return IMPROVEMENT;
        if (score.compareTo(BigDecimal.valueOf(80)) < 0) return DEVELOPING;
        return STRENGTH;
    }
}
