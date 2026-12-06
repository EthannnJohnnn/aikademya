package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.SchoolDashboardResponse;
import com.csit321g3.tres.dto.SchoolDashboardResponse.TeacherProgress;
import com.csit321g3.tres.entity.ModuleProgress;
import com.csit321g3.tres.entity.ProgressStatus;
import com.csit321g3.tres.repository.ModuleProgressRepository;
import com.csit321g3.tres.repository.UserRepository;
import java.time.Instant;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SchoolDashboardService {
    private final SchoolAccessService access;
    private final UserRepository users;
    private final ModuleProgressRepository progress;

    public SchoolDashboardService(SchoolAccessService access, UserRepository users, ModuleProgressRepository progress) {
        this.access = access; this.users = users; this.progress = progress;
    }

    public SchoolDashboardResponse get(Authentication authentication) {
        var school = access.administrator(authentication).getSchool();
        // Scope both queries at the database; never fetch all schools and filter in the client.
        var teachers = users.findTeachersInSchool(school.getSchoolId());
        Map<Integer, List<ModuleProgress>> byTeacher = new HashMap<>();
        for (var row : progress.findSchoolTeacherProgress(school.getSchoolId())) {
            byTeacher.computeIfAbsent(row.getUser().getUserId(), key -> new ArrayList<>()).add(row);
        }
        var rows = teachers.stream().map(teacher -> {
            Map<Long, ProgressStatus> byModule = new HashMap<>();
            Instant lastUpdated = null;
            for (var row : byTeacher.getOrDefault(teacher.getUserId(), List.of())) {
                // Legacy duplicate links count once; highest recorded state wins.
                byModule.merge(row.getModule().getId(), row.getStatus(),
                    (left, right) -> left.ordinal() >= right.ordinal() ? left : right);
                if (row.getUpdatedAt() != null && (lastUpdated == null || row.getUpdatedAt().isAfter(lastUpdated))) {
                    lastUpdated = row.getUpdatedAt();
                }
            }
            int started = (int) byModule.values().stream().filter(state -> state != ProgressStatus.NOT_STARTED).count();
            int completed = (int) byModule.values().stream().filter(state -> state == ProgressStatus.COMPLETED).count();
            return new TeacherProgress(teacher.getUserId(), teacher.getEmail(), byModule.size(), started, completed, lastUpdated);
        }).toList();
        return new SchoolDashboardResponse(school.getSchoolId(), school.getSchoolName(), Instant.now(), rows);
    }
}
