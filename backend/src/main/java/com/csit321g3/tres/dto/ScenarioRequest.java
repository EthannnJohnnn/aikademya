package com.csit321g3.tres.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ScenarioRequest(
        @NotNull @Positive Long lessonId,
        @NotBlank @Size(max = 2000) String situation,
        @Size(max = 255) String title,
        @Size(max = 1000) String prompt,
        @Positive Integer scenarioOrder,
        List<@Valid ScenarioOptionRequest> options) {
}