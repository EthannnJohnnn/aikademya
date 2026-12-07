package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.DiagnosticResultRequest;
import com.csit321g3.tres.dto.DiagnosticResultSummaryResponse;
import com.csit321g3.tres.entity.DiagnosticResult;
import com.csit321g3.tres.service.DiagnosticEvaluationService;
import com.csit321g3.tres.service.DiagnosticResultService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/diagnostic-results")
public class DiagnosticResultController {
    private final DiagnosticResultService service;
    private final DiagnosticEvaluationService evaluationService;

    public DiagnosticResultController(DiagnosticResultService service, DiagnosticEvaluationService evaluationService) {
        this.service = service;
        this.evaluationService = evaluationService;
    }

    @GetMapping
    public List<DiagnosticResult> findAll() { return service.findAll(); }

    @GetMapping("/{id}")
    public DiagnosticResult findById(@PathVariable Integer id) { return service.findById(id); }

    @GetMapping("/{id}/summary")
    public DiagnosticResultSummaryResponse summary(@PathVariable Integer id, Authentication authentication) {
        return evaluationService.getSummary(id, (Integer) authentication.getPrincipal());
    }

    @PostMapping
    public ResponseEntity<DiagnosticResult> create(@Valid @RequestBody DiagnosticResultRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public DiagnosticResult update(@PathVariable Integer id, @Valid @RequestBody DiagnosticResultRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) { service.delete(id); }
}
