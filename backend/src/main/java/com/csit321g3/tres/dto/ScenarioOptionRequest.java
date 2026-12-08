package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ScenarioOptionRequest(
        @NotBlank @Size(max = 500) String label,
        @NotBlank @Size(max = 2000) String feedback,
        boolean recommended,
        @Positive Integer optionOrder) {
}
