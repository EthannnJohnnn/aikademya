package com.csit321g3.tres.repository;

import com.csit321g3.tres.dto.CompetencyModuleResponse;
import com.csit321g3.tres.entity.CompetencyModule;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CompetencyModuleRepository extends JpaRepository<CompetencyModule, Long> {
    @Query("""
        select new com.csit321g3.tres.dto.CompetencyModuleResponse(
            m.id, m.title, m.description, cm.displayOrder)
        from CompetencyModule cm join cm.module m
        where cm.competency.competencyId = :competencyId
        order by cm.displayOrder asc, m.id asc
        """)
    List<CompetencyModuleResponse> findMappedModules(Integer competencyId);

    Optional<CompetencyModule> findByCompetencyCompetencyIdAndModuleId(Integer competencyId, Long moduleId);

    List<CompetencyModule> findByCompetencyCompetencyIdOrderByDisplayOrderAscModuleIdAsc(Integer competencyId);

    void deleteByModuleId(Long moduleId);

    void deleteByCompetencyCompetencyId(Integer competencyId);
}
