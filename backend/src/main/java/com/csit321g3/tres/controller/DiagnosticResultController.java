package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.DiagnosticResultSummaryResponse;
import com.csit321g3.tres.dto.TeacherDiagnosticHistoryItem;
import com.csit321g3.tres.service.DiagnosticEvaluationService;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/diagnostic-results")
public class DiagnosticResultController {
    private final DiagnosticEvaluationService evaluationService;

    public DiagnosticResultController(DiagnosticEvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @GetMapping("/mine")
    public ResponseEntity<List<TeacherDiagnosticHistoryItem>> mine(Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(evaluationService.getMyResults((Integer) authentication.getPrincipal()));
    }

    @GetMapping
    @ResponseStatus(HttpStatus.GONE)
    public void legacyFindAllDisabled() {}

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.GONE)
    public void legacyFindByIdDisabled(@PathVariable Integer id) {}

    @GetMapping("/{id}/summary")
    public DiagnosticResultSummaryResponse summary(@PathVariable Integer id, Authentication authentication) {
        return evaluationService.getSummary(id, (Integer) authentication.getPrincipal());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.GONE)
    public void legacyCreateDisabled() {}

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.GONE)
    public void legacyUpdateDisabled(@PathVariable Integer id) {}

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.GONE)
    public void legacyDeleteDisabled(@PathVariable Integer id) {}
}
