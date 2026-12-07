package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.TeacherProgressResponse;
import com.csit321g3.tres.dto.TeacherProgressResponse.Module;
import com.csit321g3.tres.repository.ModuleProgressRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TeacherProgressService {
    private final ModuleProgressRepository progress;
    private final SchoolAccessService access;

    public TeacherProgressService(ModuleProgressRepository progress, SchoolAccessService access) {
        this.progress = progress;
        this.access = access;
    }

    public TeacherProgressResponse get(Authentication authentication) {
        var teacher = access.currentUser(authentication);
        if (!access.hasRole(teacher, "Teacher")) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        // Always use the current teacher, including users who are also administrators.
        Map<Long, Module> modules = new HashMap<>();
        for (var row : progress.findByUserUserId(teacher.getUserId())) {
            var next = new Module(row.getModule().getId(), row.getModule().getTitle(), row.getStatus(), row.getUpdatedAt());
            modules.merge(next.moduleId(), next, (left, right) -> new Module(left.moduleId(), left.title(),
                left.status().ordinal() >= right.status().ordinal() ? left.status() : right.status(),
                latest(left.updatedAt(), right.updatedAt())));
        }
        return new TeacherProgressResponse(modules.values().stream()
            .sorted(Comparator.comparing(Module::title, String.CASE_INSENSITIVE_ORDER).thenComparing(Module::moduleId))
            .toList());
    }

    private static Instant latest(Instant left, Instant right) {
        if (left == null) return right;
        if (right == null) return left;
        return left.isAfter(right) ? left : right;
    }
}
