package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.AssessmentAttempt;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, Integer> {
    boolean existsByAssessment_AssessmentId(Integer assessmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from AssessmentAttempt attempt where attempt.attemptId = :attemptId")
    Optional<AssessmentAttempt> findByIdForEvaluation(@Param("attemptId") Integer attemptId);

    @Query("""
        select a from AssessmentAttempt a
        where a.user.userId = :userId and a.assessment.assessmentId = :assessmentId
          and not exists (select r.responseId from Response r where r.attempt = a)
          and not exists (select d.resultId from DiagnosticResult d where d.attempt = a)
        order by a.attemptId desc
        """)
    List<AssessmentAttempt> findUnsubmittedAttempts(
            @Param("userId") Integer userId, @Param("assessmentId") Integer assessmentId);
}
