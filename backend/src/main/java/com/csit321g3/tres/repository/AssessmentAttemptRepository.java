package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.AssessmentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Integer> {
    boolean existsByAssessment_AssessmentId(Integer assessmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from AssessmentAttempt attempt where attempt.attemptId = :attemptId")
    Optional<AssessmentAttempt> findByIdForEvaluation(@Param("attemptId") Integer attemptId);
}
