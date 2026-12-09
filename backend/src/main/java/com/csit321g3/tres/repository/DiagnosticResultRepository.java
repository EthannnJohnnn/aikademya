package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.DiagnosticResult;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiagnosticResultRepository extends JpaRepository<DiagnosticResult, Integer> {
    boolean existsByAttempt_AttemptId(Integer attemptId);
    boolean existsByAttempt_User_UserId(Integer userId);
    boolean existsByAttempt_User_UserIdAndAttempt_Assessment_AssessmentId(Integer userId, Integer assessmentId);
    Optional<DiagnosticResult> findByAttempt_AttemptId(Integer attemptId);
    List<DiagnosticResult> findByAttempt_User_UserIdOrderByResultIdDesc(Integer userId);
}
