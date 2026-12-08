package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.LessonCompletion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonCompletionRepository extends JpaRepository<LessonCompletion, Long> {
    boolean existsByTeacherUserIdAndLessonId(Integer teacherId, Long lessonId);
}
