package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.CompetencyScore;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CompetencyScoreRepository
        extends JpaRepository<CompetencyScore, Integer> {

    boolean existsByCompetency_CompetencyId(Integer competencyId);

    boolean existsByResult_ResultId(Integer resultId);

    List<CompetencyScore> findByResult_ResultIdOrderByCompetency_CompetencyId(Integer resultId);
}
