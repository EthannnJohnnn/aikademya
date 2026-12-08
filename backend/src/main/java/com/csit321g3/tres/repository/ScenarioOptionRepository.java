package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.ScenarioOption;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScenarioOptionRepository extends JpaRepository<ScenarioOption, Long> {
    List<ScenarioOption> findByScenarioIdInOrderByOptionOrderAscIdAsc(Collection<Long> scenarioIds);

    Optional<ScenarioOption> findByIdAndScenarioId(Long id, Long scenarioId);

    boolean existsByScenarioId(Long scenarioId);

    void deleteByScenarioId(Long scenarioId);
}
