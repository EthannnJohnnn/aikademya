package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Integer> {
    boolean existsByCompetencyId(Integer competencyId);

    boolean existsByAssessment_AssessmentId(Integer assessmentId);

    long countByAssessment_AssessmentId(Integer assessmentId);

    List<Question> findByAssessment_AssessmentIdOrderByQuestionIdAsc(Integer assessmentId);
}
