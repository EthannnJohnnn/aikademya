package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.DiagnosticResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DiagnosticResultRepository extends JpaRepository<DiagnosticResult, Integer> {
    boolean existsByAttempt_AttemptId(Integer attemptId);
    Optional<DiagnosticResult> findByAttempt_AttemptId(Integer attemptId);
}
