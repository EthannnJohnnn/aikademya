package com.csit321g3.tres.dto;

import java.util.List;

public record AdminScenarioResponse(
        Long id,
        Long lessonId,
        String title,
        String situation,
        String prompt,
        Integer scenarioOrder,
        List<AdminScenarioOptionResponse> options) {}
