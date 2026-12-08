package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.ProgressStatus;
import java.time.Instant;

public record PersonalizedPathwayModuleResponse(
        Long moduleId,
        String title,
        String description,
        Integer sequenceNumber,
        ProgressStatus status,
        Instant updatedAt,
        boolean isNext) {}
