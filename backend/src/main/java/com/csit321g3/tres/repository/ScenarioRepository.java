package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.Scenario;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ScenarioRepository extends JpaRepository<Scenario, Long> {
    boolean existsByLessonId(Long lessonId);

    long countByLessonId(Long lessonId);

    @Query("""
        select count(s) from Scenario s where s.lesson.module.id = :moduleId
        and exists (select o.id from ScenarioOption o where o.scenario = s)
        """)
    long countInteractiveByModule(Long moduleId);

    @Query("""
        select count(s) from Scenario s where s.lesson.module.id = :moduleId
        and exists (select o.id from ScenarioOption o where o.scenario = s)
        and not exists (select r.id from ScenarioResponse r where r.scenario = s
            and r.teacher.userId = :teacherId and r.selectedOption.scenario = s)
        """)
    long countUnansweredInteractiveByModule(Long moduleId, Integer teacherId);

    @Query("""
        select count(s) from Scenario s where s.lesson.module.id = :moduleId
        and exists (select o.id from ScenarioOption o where o.scenario = s)
        and not exists (select r.id from ScenarioResponse r where r.scenario = s
            and r.teacher.userId = :teacherId and r.selectedOption.scenario = s
            and (r.selectedOption.recommended = true
                or not exists (select rec.id from ScenarioOption rec where rec.scenario = s and rec.recommended = true)))
        """)
    long countUnpassedInteractiveByModule(Long moduleId, Integer teacherId);

    @Query("""
        select count(s) from Scenario s where s.lesson.id = :lessonId
        and exists (select o.id from ScenarioOption o where o.scenario = s)
        and not exists (select r.id from ScenarioResponse r where r.scenario = s
            and r.teacher.userId = :teacherId and r.selectedOption.scenario = s
            and (r.selectedOption.recommended = true
                or not exists (select rec.id from ScenarioOption rec where rec.scenario = s and rec.recommended = true)))
        """)
    long countUnpassedInteractiveByLesson(Long lessonId, Integer teacherId);

    @Query("""
        select s from Scenario s
        where s.lesson.id = :lessonId
        order by s.scenarioOrder asc nulls last, s.id asc
        """)
    List<Scenario> findOrderedByLessonId(Long lessonId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Scenario> findLockedByIdAndLessonIdAndLessonModuleId(Long id, Long lessonId, Long moduleId);
}
