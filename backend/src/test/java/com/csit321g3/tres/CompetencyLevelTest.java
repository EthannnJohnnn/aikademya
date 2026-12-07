package com.csit321g3.tres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.csit321g3.tres.entity.CompetencyLevel;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CompetencyLevelTest {
    @Test
    void appliesConfirmedImprovementDevelopingAndStrengthThresholds() {
        assertEquals(CompetencyLevel.IMPROVEMENT, CompetencyLevel.fromScore(new BigDecimal("59.9")));
        assertEquals(CompetencyLevel.DEVELOPING, CompetencyLevel.fromScore(new BigDecimal("60.0")));
        assertEquals(CompetencyLevel.DEVELOPING, CompetencyLevel.fromScore(new BigDecimal("79.9")));
        assertEquals(CompetencyLevel.STRENGTH, CompetencyLevel.fromScore(new BigDecimal("80.0")));
        assertNull(CompetencyLevel.fromScore(null));
    }
}
