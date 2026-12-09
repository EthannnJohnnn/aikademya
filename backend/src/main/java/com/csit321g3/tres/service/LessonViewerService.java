package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ViewerLesson;
import com.csit321g3.tres.entity.LessonCompletion;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.LessonCompletionRepository;
import com.csit321g3.tres.repository.LessonRepository;
import com.csit321g3.tres.repository.ScenarioRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LessonViewerService {
    private final SchoolAccessService access;
    private final LearningModuleService modules;
    private final LessonRepository lessons;
    private final LessonCompletionRepository completions;
    private final ScenarioRepository scenarios;
    private final LessonProgressService progress;

    public LessonViewerService(SchoolAccessService access, LearningModuleService modules,
                               LessonRepository lessons, LessonCompletionRepository completions,
                               ScenarioRepository scenarios, LessonProgressService progress) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
        this.completions = completions;
        this.scenarios = scenarios;
        this.progress = progress;
    }

    private User teacher(Authentication authentication) {
        var user = access.currentUser(authentication);
        if (!access.hasRole(user, Role.TEACHER)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }

    @Transactional(readOnly = true)
    public List<ViewerLesson> list(Long moduleId, Authentication authentication) {
        var user = teacher(authentication);
        modules.getById(moduleId);
        return lessons.findForViewer(moduleId, user.getUserId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void complete(Long moduleId, Long lessonId, Authentication authentication) {
        var user = teacher(authentication);
        progress.lockTeacher(user.getUserId());
        var lesson = lessons.findLockedByIdAndModuleId(lessonId, moduleId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!completions.existsByTeacherUserIdAndLessonId(user.getUserId(), lessonId)) {
            if (!StringUtils.hasText(lesson.getContentText()) && !StringUtils.hasText(lesson.getImageUrl())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Lesson has no published content");
            }
            if (scenarios.countUnpassedInteractiveByLesson(lessonId, user.getUserId()) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Complete all practice scenarios with the recommended choice before marking this lesson complete");
            }
            completions.saveAndFlush(new LessonCompletion(user, lesson));
        }
        // Repeated legacy marks also reconcile missing progress, without counting twice.
        progress.advance(user, lesson.getModule());
    }
}
