package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.*;
import com.csit321g3.tres.entity.Competency;
import com.csit321g3.tres.service.AdminContentService;
import com.csit321g3.tres.service.CompetencyModuleService;
import com.csit321g3.tres.service.ContentImageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/content")
public class AdminContentController {
    private final AdminContentService contentService;
    private final CompetencyModuleService mappingService;
    private final ContentImageService imageService;

    public AdminContentController(
            AdminContentService contentService,
            CompetencyModuleService mappingService,
            ContentImageService imageService) {
        this.contentService = contentService;
        this.mappingService = mappingService;
        this.imageService = imageService;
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

    @PutMapping("/modules/{moduleId}/lessons/reorder")
    public ResponseEntity<List<AdminLessonResponse>> reorderLessons(
            @PathVariable @Positive Long moduleId,
            @Valid @RequestBody ReorderIdsRequest request,
            Authentication authentication) {
        return ok(contentService.reorderLessons(moduleId, request.ids(), authentication));
    }

    // --- Uploaded Images ---

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadedImageResponse> uploadImage(
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        return created(imageService.upload(file, authentication));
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

    @PutMapping("/competencies/{competencyId}")
    public ResponseEntity<Competency> updateCompetency(
            @PathVariable @Positive Integer competencyId,
            @Valid @RequestBody CompetencyRequest request,
            Authentication authentication) {
        return ok(contentService.updateCompetency(competencyId, request, authentication));
    }

    @DeleteMapping("/competencies/{competencyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompetency(
            @PathVariable @Positive Integer competencyId,
            Authentication authentication) {
        contentService.deleteCompetency(competencyId, authentication);
    }

    @GetMapping("/competencies/{competencyId}/modules")
    public ResponseEntity<List<CompetencyModuleResponse>> listMappings(
            @PathVariable @Positive Integer competencyId,
            Authentication authentication) {
        return ok(mappingService.listForAdmin(competencyId, authentication));
    }

    @PutMapping("/competencies/{competencyId}/modules/reorder")
    public ResponseEntity<List<CompetencyModuleResponse>> reorderMappings(
            @PathVariable @Positive Integer competencyId,
            @Valid @RequestBody ReorderIdsRequest request,
            Authentication authentication) {
        return ok(mappingService.reorder(competencyId, request.ids(), authentication));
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

    // --- Diagnostic Assessments & Questions ---

    @GetMapping("/assessments")
    public ResponseEntity<List<AdminAssessmentResponse>> listAssessments(Authentication authentication) {
        return ok(contentService.listAssessments(authentication));
    }

    @PostMapping("/assessments")
    public ResponseEntity<AdminAssessmentResponse> createAssessment(
            @Valid @RequestBody AssessmentRequest request,
            Authentication authentication) {
        return created(contentService.createAssessment(request, authentication));
    }

    @PutMapping("/assessments/{assessmentId}")
    public ResponseEntity<AdminAssessmentResponse> updateAssessment(
            @PathVariable @Positive Integer assessmentId,
            @Valid @RequestBody AssessmentRequest request,
            Authentication authentication) {
        return ok(contentService.updateAssessment(assessmentId, request, authentication));
    }

    @DeleteMapping("/assessments/{assessmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssessment(
            @PathVariable @Positive Integer assessmentId,
            Authentication authentication) {
        contentService.deleteAssessment(assessmentId, authentication);
    }

    @GetMapping("/assessments/{assessmentId}/questions")
    public ResponseEntity<List<AdminQuestionResponse>> listQuestions(
            @PathVariable @Positive Integer assessmentId,
            Authentication authentication) {
        return ok(contentService.listQuestions(assessmentId, authentication));
    }

    @PostMapping("/questions")
    public ResponseEntity<AdminQuestionResponse> createQuestion(
            @Valid @RequestBody QuestionRequest request,
            Authentication authentication) {
        return created(contentService.createQuestion(request, authentication));
    }

    @PutMapping("/questions/{questionId}")
    public ResponseEntity<AdminQuestionResponse> updateQuestion(
            @PathVariable @Positive Integer questionId,
            @Valid @RequestBody QuestionRequest request,
            Authentication authentication) {
        return ok(contentService.updateQuestion(questionId, request, authentication));
    }

    @DeleteMapping("/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(
            @PathVariable @Positive Integer questionId,
            Authentication authentication) {
        contentService.deleteQuestion(questionId, authentication);
    }
}
