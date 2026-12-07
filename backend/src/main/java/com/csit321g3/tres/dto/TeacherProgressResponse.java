package com.csit321g3.tres.dto;

import com.csit321g3.tres.entity.ProgressStatus;
import java.time.Instant;
import java.util.List;

public record TeacherProgressResponse(List<Module> modules) {
    public record Module(Long moduleId, String title, ProgressStatus status, Instant updatedAt) {}
}
