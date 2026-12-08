package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.QuestionChoice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionChoiceRepository extends JpaRepository<QuestionChoice, Integer> {
    java.util.List<QuestionChoice> findByQuestion_QuestionIdOrderByPositionAsc(Integer questionId);
}
