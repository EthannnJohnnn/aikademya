package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.LessonCompletion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonCompletionRepository extends JpaRepository<LessonCompletion, Long> {
    boolean existsByTeacherUserIdAndLessonId(Integer teacherId, Long lessonId);

    interface CompletedModule {
        Integer getTeacherId();
        Long getModuleId();
    }

    @org.springframework.data.jpa.repository.Query("""
        select distinct c.teacher.userId as teacherId, c.lesson.module.id as moduleId
        from LessonCompletion c order by c.teacher.userId, c.lesson.module.id
        """)
    org.springframework.data.domain.Slice<CompletedModule> findCompletedModules(
        org.springframework.data.domain.Pageable pageable);
}
