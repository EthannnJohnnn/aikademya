package com.csit321g3.tres.dto;

import java.util.List;

public record ViewerScenario(
        Long id,
        String title,
        String situation,
        String prompt,
        Integer scenarioOrder,
        List<ViewerScenarioOption> options,
        ViewerScenarioAttempt attempt) {}
