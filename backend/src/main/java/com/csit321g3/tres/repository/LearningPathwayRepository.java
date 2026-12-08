package com.csit321g3.tres.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.csit321g3.tres.entity.LearningPathway;

public interface LearningPathwayRepository extends JpaRepository<LearningPathway, Integer> {
    boolean existsByUser_UserId(Integer userId);
    boolean existsByResult_ResultId(Integer resultId);
    java.util.List<LearningPathway> findAllByUser_UserIdAndResult_ResultIdOrderByPathwayIdAsc(
            Integer userId, Integer resultId);
}
