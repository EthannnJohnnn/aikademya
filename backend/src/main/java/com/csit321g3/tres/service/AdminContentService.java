package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.*;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminContentService {
    private static final String ADMINISTRATOR = "Administrator";

    private final SchoolAccessService access;
    private final LearningModuleService moduleService;
    private final LessonService lessonService;
    private final ScenarioService scenarioService;
    private final CompetencyService competencyService;
    private final LessonRepository lessonRepository;
    private final ScenarioRepository scenarioRepository;
    private final ScenarioOptionRepository scenarioOptionRepository;
    private final CompetencyModuleRepository competencyModuleRepository;

    public AdminContentService(
            SchoolAccessService access,
            LearningModuleService moduleService,
            LessonService lessonService,
            ScenarioService scenarioService,
            CompetencyService competencyService,
            LessonRepository lessonRepository,
            ScenarioRepository scenarioRepository,
            ScenarioOptionRepository scenarioOptionRepository,
            CompetencyModuleRepository competencyModuleRepository) {
        this.access = access;
        this.moduleService = moduleService;
        this.lessonService = lessonService;
        this.scenarioService = scenarioService;
        this.competencyService = competencyService;
        this.lessonRepository = lessonRepository;
        this.scenarioRepository = scenarioRepository;
        this.scenarioOptionRepository = scenarioOptionRepository;
        this.competencyModuleRepository = competencyModuleRepository;
    }

    private void requireAdministrator(Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, ADMINISTRATOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator role is required");
        }
    }

    // --- Modules ---

    @Transactional(readOnly = true)
    public List<AdminModuleResponse> listModules(Authentication authentication) {
        requireAdministrator(authentication);
        return moduleService.getAll().stream()
                .sorted(Comparator.comparing(LearningModule::getTitle, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(LearningModule::getId))
                .map(this::toModuleResponse)
                .toList();
    }

    @Transactional
    public AdminModuleResponse createModule(AdminModuleRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        LearningModule module = new LearningModule();
        module.setTitle(request.title().trim());
        module.setDescription(normalizeOptionalText(request.description()));
        return toModuleResponse(moduleService.create(module));
    }

    @Transactional
    public AdminModuleResponse updateModule(Long moduleId, AdminModuleRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        LearningModule input = new LearningModule();
        input.setTitle(request.title().trim());
        input.setDescription(request.description() == null ? "" : request.description().trim());
        return toModuleResponse(moduleService.update(moduleId, input));
    }

    @Transactional
    public void deleteModule(Long moduleId, Authentication authentication) {
        requireAdministrator(authentication);
        moduleService.getById(moduleId);
        // Let LearningModuleService enforce lesson, progress, and pathway guards before clearing competency links.
        if (lessonRepository.existsByModuleId(moduleId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Delete this module's lessons first");
        }
        competencyModuleRepository.deleteByModuleId(moduleId);
        moduleService.delete(moduleId);
    }

    // --- Lessons ---

    @Transactional(readOnly = true)
    public List<AdminLessonResponse> listLessons(Long moduleId, Authentication authentication) {
        requireAdministrator(authentication);
        moduleService.getById(moduleId);
        return lessonRepository.findOrderedByModuleId(moduleId).stream()
                .map(this::toLessonResponse)
                .toList();
    }

    @Transactional
    public AdminLessonResponse createLesson(LessonRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        return toLessonResponse(lessonService.create(request));
    }

    @Transactional
    public AdminLessonResponse updateLesson(Long lessonId, LessonRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        return toLessonResponse(lessonService.update(lessonId, request));
    }

    @Transactional
    public void deleteLesson(Long lessonId, Authentication authentication) {
        requireAdministrator(authentication);
        lessonService.delete(lessonId);
    }

    @Transactional
    public List<AdminLessonResponse> reorderLessons(Long moduleId, List<Long> lessonIds, Authentication authentication) {
        requireAdministrator(authentication);
        moduleService.getById(moduleId);
        List<Lesson> current = lessonRepository.findOrderedByModuleId(moduleId);
        if (lessonIds == null || lessonIds.size() != current.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide all lesson IDs for this module");
        }
        Set<Long> unique = new HashSet<>(lessonIds);
        if (unique.size() != current.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate lesson IDs are not allowed");
        }
        Map<Long, Lesson> byId = new HashMap<>();
        for (Lesson lesson : current) {
            byId.put(lesson.getId(), lesson);
        }
        for (int i = 0; i < lessonIds.size(); i++) {
            Lesson lesson = byId.get(lessonIds.get(i));
            if (lesson == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lesson ID does not belong to this module");
            }
            lesson.setLessonOrder(i + 1);
        }
        lessonRepository.saveAll(current);
        return lessonRepository.findOrderedByModuleId(moduleId).stream()
                .map(this::toLessonResponse)
                .toList();
    }

    // --- Scenarios ---

    @Transactional(readOnly = true)
    public List<AdminScenarioResponse> listScenarios(Long lessonId, Authentication authentication) {
        requireAdministrator(authentication);
        lessonService.getById(lessonId);
        List<Scenario> ordered = scenarioRepository.findOrderedByLessonId(lessonId);
        if (ordered.isEmpty()) return List.of();
        List<Long> ids = ordered.stream().map(Scenario::getId).toList();
        Map<Long, List<AdminScenarioOptionResponse>> optionsByScenario = new HashMap<>();
        for (ScenarioOption option : scenarioOptionRepository.findByScenarioIdInOrderByOptionOrderAscIdAsc(ids)) {
            optionsByScenario
                    .computeIfAbsent(option.getScenario().getId(), ignored -> new ArrayList<>())
                    .add(toOptionResponse(option));
        }
        return ordered.stream()
                .map(scenario -> new AdminScenarioResponse(
                        scenario.getId(),
                        scenario.getLesson().getId(),
                        scenario.getTitle(),
                        scenario.getSituation(),
                        scenario.getPrompt(),
                        scenario.getScenarioOrder(),
                        optionsByScenario.getOrDefault(scenario.getId(), List.of())))
                .toList();
    }

    @Transactional
    public AdminScenarioResponse createScenario(ScenarioRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        Scenario saved = scenarioService.create(request);
        return toScenarioResponse(saved);
    }

    @Transactional
    public AdminScenarioResponse updateScenario(Long scenarioId, ScenarioRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        Scenario saved = scenarioService.update(scenarioId, request);
        return toScenarioResponse(saved);
    }

    @Transactional
    public void deleteScenario(Long scenarioId, Authentication authentication) {
        requireAdministrator(authentication);
        scenarioService.delete(scenarioId);
    }

    // --- Competencies ---

    @Transactional(readOnly = true)
    public List<Competency> listCompetencies(Authentication authentication) {
        requireAdministrator(authentication);
        return competencyService.findAll().stream()
                .sorted(Comparator.comparing(Competency::getCompetencyId))
                .toList();
    }

    @Transactional
    public Competency createCompetency(CompetencyRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        String trimmed = request.name().trim();
        boolean duplicate = competencyService.findAll().stream()
                .anyMatch(item -> item.getName() != null && item.getName().trim().equalsIgnoreCase(trimmed));
        if (duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Competency name already exists");
        }
        return competencyService.create(request);
    }

    @Transactional
    public Competency updateCompetency(Integer competencyId, CompetencyRequest request, Authentication authentication) {
        requireAdministrator(authentication);
        competencyService.findById(competencyId);
        String trimmed = request.name().trim();
        boolean duplicate = competencyService.findAll().stream()
                .anyMatch(item -> !Objects.equals(item.getCompetencyId(), competencyId)
                        && item.getName() != null
                        && item.getName().trim().equalsIgnoreCase(trimmed));
        if (duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Competency name already exists");
        }
        return competencyService.update(competencyId, request);
    }

    @Transactional
    public void deleteCompetency(Integer competencyId, Authentication authentication) {
        requireAdministrator(authentication);
        competencyService.findById(competencyId);
        competencyModuleRepository.deleteByCompetencyCompetencyId(competencyId);
        competencyService.delete(competencyId);
    }

    private AdminModuleResponse toModuleResponse(LearningModule module) {
        return new AdminModuleResponse(
                module.getId(),
                module.getTitle(),
                module.getDescription(),
                lessonRepository.countByModuleId(module.getId()));
    }

    private AdminLessonResponse toLessonResponse(Lesson lesson) {
        return new AdminLessonResponse(
                lesson.getId(),
                lesson.getModule().getId(),
                lesson.getTitle(),
                lesson.getContentText(),
                lesson.getImageUrl(),
                lesson.getImageAlt(),
                lesson.getLessonOrder(),
                scenarioRepository.countByLessonId(lesson.getId()));
    }

    private AdminScenarioResponse toScenarioResponse(Scenario scenario) {
        List<AdminScenarioOptionResponse> opts = scenarioOptionRepository
                .findByScenarioIdInOrderByOptionOrderAscIdAsc(List.of(scenario.getId()))
                .stream()
                .map(this::toOptionResponse)
                .toList();
        return new AdminScenarioResponse(
                scenario.getId(),
                scenario.getLesson().getId(),
                scenario.getTitle(),
                scenario.getSituation(),
                scenario.getPrompt(),
                scenario.getScenarioOrder(),
                opts);
    }

    private AdminScenarioOptionResponse toOptionResponse(ScenarioOption option) {
        return new AdminScenarioOptionResponse(
                option.getId(),
                option.getLabel(),
                option.getFeedback(),
                option.isRecommended(),
                option.getOptionOrder());
    }

    private static String normalizeOptionalText(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
