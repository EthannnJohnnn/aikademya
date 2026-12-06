package com.csit321g3.tres.dto;

import java.time.Instant;
import java.util.List;

public record SchoolDashboardResponse(Integer schoolId, String schoolName, Instant generatedAt,
        List<TeacherProgress> teachers) {
    public record TeacherProgress(Integer id, String email, int total, int started, int completed,
            Instant lastUpdated) {}
}
