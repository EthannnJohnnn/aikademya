package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.Lesson;
import com.csit321g3.tres.dto.ViewerLesson;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LessonRepository extends JpaRepository<Lesson, Long> {
    boolean existsByModuleId(Long moduleId);

    @Query("""
        select new com.csit321g3.tres.dto.ViewerLesson(l.id, l.title, l.contentText, l.imageUrl,
            l.imageAlt, l.lessonOrder, case when c.id is null then false else true end)
        from Lesson l left join LessonCompletion c on c.lesson = l and c.teacher.userId = :teacherId
        where l.module.id = :moduleId order by l.lessonOrder asc nulls last, l.id
        """)
    List<ViewerLesson> findForViewer(Long moduleId, Integer teacherId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Lesson> findLockedByIdAndModuleId(Long id, Long moduleId);

    Optional<Lesson> findByIdAndModuleId(Long id, Long moduleId);

    long countByModuleId(Long moduleId);

    @Query("""
        select l from Lesson l
        where l.module.id = :moduleId
        order by l.lessonOrder asc nulls last, l.id asc
        """)
    List<Lesson> findOrderedByModuleId(Long moduleId);
}
