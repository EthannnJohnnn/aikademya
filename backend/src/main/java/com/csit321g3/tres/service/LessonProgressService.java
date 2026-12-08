package com.csit321g3.tres.service;

import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LessonProgressService {
    private final UserRepository users;
    private final LearningModuleRepository modules;
    private final LessonRepository lessons;
    private final ModuleProgressRepository progress;

    public LessonProgressService(UserRepository users, LearningModuleRepository modules,
            LessonRepository lessons, ModuleProgressRepository progress) {
        this.users = users;
        this.modules = modules;
        this.lessons = lessons;
        this.progress = progress;
    }

    // Lock before the lesson row. This also serializes different lessons completed
    // concurrently by one teacher, including the first progress-row creation.
    @Transactional(propagation = Propagation.MANDATORY)
    public User lockTeacher(Integer userId) {
        return users.lockForProgressUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void advance(User teacher, LearningModule module) {
        var rows = progress.findByUserUserIdAndModuleIdOrderByProgressIdAsc(teacher.getUserId(), module.getId());
        var current = rows.stream().map(ModuleProgress::getStatus)
            .max(java.util.Comparator.naturalOrder()).orElse(ProgressStatus.NOT_STARTED);
        // Preserve historical/manual achievements, even after content edits or moves.
        if (current == ProgressStatus.COMPLETED) return;

        var required = lessons.findForViewer(module.getId(), teacher.getUserId());
        if (required.isEmpty() || required.stream().noneMatch(lesson -> lesson.completed())) return;
        boolean finished = required.stream().allMatch(lesson -> lesson.completed()
            && (StringUtils.hasText(lesson.contentText()) || StringUtils.hasText(lesson.imageUrl())));
        var next = finished ? ProgressStatus.COMPLETED : ProgressStatus.IN_PROGRESS;
        if (next.ordinal() <= current.ordinal()) return;

        // Keep old duplicate IDs intact; consumers already use the highest status.
        var row = rows.isEmpty() ? new ModuleProgress() : rows.getFirst();
        row.setUser(teacher);
        row.setModule(module);
        row.setStatus(next);
        row.setUpdatedAt(Instant.now().truncatedTo(ChronoUnit.MICROS));
        progress.save(row);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reconcile(Integer teacherId, Long moduleId) {
        var teacher = users.lockForProgressUpdate(teacherId);
        var module = modules.findById(moduleId);
        if (teacher.isPresent() && module.isPresent()) advance(teacher.get(), module.get());
    }
}
