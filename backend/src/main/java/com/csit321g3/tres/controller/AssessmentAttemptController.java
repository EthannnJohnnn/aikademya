package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.AssessmentAttemptRequest;
import com.csit321g3.tres.dto.QuestionnaireSubmissionRequest;
import com.csit321g3.tres.dto.QuestionnaireSubmissionResponse;
import com.csit321g3.tres.dto.DiagnosticResultSummaryResponse;
import com.csit321g3.tres.entity.AssessmentAttempt;
import com.csit321g3.tres.service.AssessmentAttemptService;
import com.csit321g3.tres.service.DiagnosticEvaluationService;
import com.csit321g3.tres.service.ResponseService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/assessment-attempts")
public class AssessmentAttemptController {
    private final AssessmentAttemptService service;
    private final ResponseService responseService;
    private final DiagnosticEvaluationService evaluationService;

    public AssessmentAttemptController(AssessmentAttemptService service, ResponseService responseService,
            DiagnosticEvaluationService evaluationService) {
        this.service = service;
        this.responseService = responseService;
        this.evaluationService = evaluationService;
    }

    @GetMapping
    public List<AssessmentAttempt> findAll() { return service.findAll(); }

    @GetMapping("/{id}")
    public AssessmentAttempt findById(@PathVariable Integer id) { return service.findById(id); }

    @PostMapping("/{id}/responses")
    public ResponseEntity<List<QuestionnaireSubmissionResponse>> submitResponses(
            @PathVariable Integer id, @Valid @RequestBody QuestionnaireSubmissionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(responseService.submit(id, request));
    }

    @PostMapping("/{id}/diagnostic-result")
    public DiagnosticResultSummaryResponse evaluate(
            @PathVariable Integer id, Authentication authentication) {
        return evaluationService.evaluateAttempt(id, (Integer) authentication.getPrincipal());
    }

    @PostMapping
    public ResponseEntity<AssessmentAttempt> create(@Valid @RequestBody AssessmentAttemptRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public AssessmentAttempt update(@PathVariable Integer id, @Valid @RequestBody AssessmentAttemptRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) { service.delete(id); }
}
