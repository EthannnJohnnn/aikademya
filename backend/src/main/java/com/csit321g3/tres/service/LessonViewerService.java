package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ViewerLesson;
import com.csit321g3.tres.entity.LessonCompletion;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.LessonCompletionRepository;
import com.csit321g3.tres.repository.LessonRepository;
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

    public LessonViewerService(SchoolAccessService access, LearningModuleService modules,
                               LessonRepository lessons, LessonCompletionRepository completions) {
        this.access = access;
        this.modules = modules;
        this.lessons = lessons;
        this.completions = completions;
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
        // Serialize simultaneous marks for this lesson before checking the teacher's receipt.
        var lesson = lessons.findLockedByIdAndModuleId(lessonId, moduleId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (completions.existsByTeacherUserIdAndLessonId(user.getUserId(), lessonId)) return;
        if (!StringUtils.hasText(lesson.getContentText()) && !StringUtils.hasText(lesson.getImageUrl())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lesson has no published content");
        }
        completions.save(new LessonCompletion(user, lesson));
    }
}
