package com.csit321g3.tres.dto;

public record ModuleProgressResponse(
    Integer progressId,
    Integer userId,
    Long moduleId,
    com.csit321g3.tres.entity.ProgressStatus status,
    java.time.Instant updatedAt
) {}
