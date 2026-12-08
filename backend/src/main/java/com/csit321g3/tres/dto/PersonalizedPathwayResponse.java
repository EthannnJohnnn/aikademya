package com.csit321g3.tres.dto;

import java.util.List;

public record PersonalizedPathwayResponse(
        Integer resultId,
        Integer pathwayId,
        String assessmentTitle,
        List<PersonalizedPathwayModuleResponse> modules) {}
