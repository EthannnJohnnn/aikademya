package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.*;
import com.csit321g3.tres.entity.Competency;
import com.csit321g3.tres.service.AdminContentService;
import com.csit321g3.tres.service.CompetencyModuleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/content")
public class AdminContentController {
    private final AdminContentService contentService;
    private final CompetencyModuleService mappingService;

    public AdminContentController(AdminContentService contentService, CompetencyModuleService mappingService) {
        this.contentService = contentService;
        this.mappingService = mappingService;
    }

    private <T> ResponseEntity<T> ok(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    private <T> ResponseEntity<T> created(T body) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(body);
    }

    // --- Modules ---

    @GetMapping("/modules")
    public ResponseEntity<List<AdminModuleResponse>> listModules(Authentication authentication) {
        return ok(contentService.listModules(authentication));
    }

    @PostMapping("/modules")
    public ResponseEntity<AdminModuleResponse> createModule(
            @Valid @RequestBody AdminModuleRequest request,
            Authentication authentication) {
        return created(contentService.createModule(request, authentication));
    }

    @PutMapping("/modules/{moduleId}")
    public ResponseEntity<AdminModuleResponse> updateModule(
            @PathVariable @Positive Long moduleId,
            @Valid @RequestBody AdminModuleRequest request,
            Authentication authentication) {
        return ok(contentService.updateModule(moduleId, request, authentication));
    }

    @DeleteMapping("/modules/{moduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable @Positive Long moduleId, Authentication authentication) {
        contentService.deleteModule(moduleId, authentication);
    }

    // --- Lessons ---

    @GetMapping("/modules/{moduleId}/lessons")
    public ResponseEntity<List<AdminLessonResponse>> listLessons(
            @PathVariable @Positive Long moduleId,
            Authentication authentication) {
        return ok(contentService.listLessons(moduleId, authentication));
    }

    @PostMapping("/lessons")
    public ResponseEntity<AdminLessonResponse> createLesson(
            @Valid @RequestBody LessonRequest request,
            Authentication authentication) {
        return created(contentService.createLesson(request, authentication));
    }

    @PutMapping("/lessons/{lessonId}")
    public ResponseEntity<AdminLessonResponse> updateLesson(
            @PathVariable @Positive Long lessonId,
            @Valid @RequestBody LessonRequest request,
            Authentication authentication) {
        return ok(contentService.updateLesson(lessonId, request, authentication));
    }

    @DeleteMapping("/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(@PathVariable @Positive Long lessonId, Authentication authentication) {
        contentService.deleteLesson(lessonId, authentication);
    }

    // --- Scenarios ---

    @GetMapping("/lessons/{lessonId}/scenarios")
    public ResponseEntity<List<AdminScenarioResponse>> listScenarios(
            @PathVariable @Positive Long lessonId,
            Authentication authentication) {
        return ok(contentService.listScenarios(lessonId, authentication));
    }

    @PostMapping("/scenarios")
    public ResponseEntity<AdminScenarioResponse> createScenario(
            @Valid @RequestBody ScenarioRequest request,
            Authentication authentication) {
        return created(contentService.createScenario(request, authentication));
    }

    @PutMapping("/scenarios/{scenarioId}")
    public ResponseEntity<AdminScenarioResponse> updateScenario(
            @PathVariable @Positive Long scenarioId,
            @Valid @RequestBody ScenarioRequest request,
            Authentication authentication) {
        return ok(contentService.updateScenario(scenarioId, request, authentication));
    }

    @DeleteMapping("/scenarios/{scenarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteScenario(@PathVariable @Positive Long scenarioId, Authentication authentication) {
        contentService.deleteScenario(scenarioId, authentication);
    }

    // --- Competencies & Module Mappings ---

    @GetMapping("/competencies")
    public ResponseEntity<List<Competency>> listCompetencies(Authentication authentication) {
        return ok(contentService.listCompetencies(authentication));
    }

    @PostMapping("/competencies")
    public ResponseEntity<Competency> createCompetency(
            @Valid @RequestBody CompetencyRequest request,
            Authentication authentication) {
        return created(contentService.createCompetency(request, authentication));
    }

    @GetMapping("/competencies/{competencyId}/modules")
    public ResponseEntity<List<CompetencyModuleResponse>> listMappings(
            @PathVariable @Positive Integer competencyId,
            Authentication authentication) {
        return ok(mappingService.listForAdmin(competencyId, authentication));
    }

    @PutMapping("/competencies/{competencyId}/modules/{moduleId}")
    public ResponseEntity<CompetencyModuleResponse> upsertMapping(
            @PathVariable @Positive Integer competencyId,
            @PathVariable @Positive Long moduleId,
            @Valid @RequestBody CompetencyModuleMappingRequest request,
            Authentication authentication) {
        return ok(mappingService.upsert(competencyId, moduleId, request.displayOrder(), authentication));
    }

    @DeleteMapping("/competencies/{competencyId}/modules/{moduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMapping(
            @PathVariable @Positive Integer competencyId,
            @PathVariable @Positive Long moduleId,
            Authentication authentication) {
        mappingService.remove(competencyId, moduleId, authentication);
    }
}
