package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CompetencyModuleMappingRequest(@NotNull @Positive Integer displayOrder) {}
