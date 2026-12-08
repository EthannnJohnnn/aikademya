package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.CompetencyModuleResponse;
import com.csit321g3.tres.service.CompetencyModuleService;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/competencies/{competencyId}/modules")
public class CompetencyModuleController {
    private final CompetencyModuleService service;

    public CompetencyModuleController(CompetencyModuleService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<CompetencyModuleResponse>> list(
            @PathVariable @Positive Integer competencyId,
            Authentication authentication) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.listForAuthenticatedUser(competencyId, authentication));
    }
}
