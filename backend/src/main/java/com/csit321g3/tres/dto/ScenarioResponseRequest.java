package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ScenarioResponseRequest(
        @NotNull @Positive Long optionId) {
}
