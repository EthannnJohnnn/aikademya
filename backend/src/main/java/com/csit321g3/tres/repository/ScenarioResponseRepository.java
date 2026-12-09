package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.ScenarioResponse;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ScenarioResponseRepository extends JpaRepository<ScenarioResponse, Long> {
    @Query("""
        select r from ScenarioResponse r
        join fetch r.selectedOption
        where r.teacher.userId = :teacherId and r.scenario.id in :scenarioIds
        """)
    List<ScenarioResponse> findByTeacherAndScenarioIds(Integer teacherId, Collection<Long> scenarioIds);

    Optional<ScenarioResponse> findByTeacherUserIdAndScenarioId(Integer teacherId, Long scenarioId);

    void deleteByScenarioId(Long scenarioId);

    @Query("""
        select distinct r.teacher.userId as teacherId, r.scenario.lesson.module.id as moduleId
        from ScenarioResponse r
        order by r.teacher.userId, r.scenario.lesson.module.id
        """)
    org.springframework.data.domain.Slice<LessonCompletionRepository.CompletedModule> findRespondedModules(
        org.springframework.data.domain.Pageable pageable);
}
