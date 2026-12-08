package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ScenarioOptionRequest;
import com.csit321g3.tres.dto.ScenarioRequest;
import com.csit321g3.tres.entity.Scenario;
import com.csit321g3.tres.entity.ScenarioOption;
import com.csit321g3.tres.repository.ScenarioOptionRepository;
import com.csit321g3.tres.repository.ScenarioRepository;
import com.csit321g3.tres.repository.ScenarioResponseRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScenarioService {

    private final ScenarioRepository repository;
    private final ScenarioOptionRepository options;
    private final ScenarioResponseRepository responses;
    private final LessonService lessonService;

    public ScenarioService(ScenarioRepository repository, ScenarioOptionRepository options,
                           ScenarioResponseRepository responses, LessonService lessonService) {
        this.repository = repository;
        this.options = options;
        this.responses = responses;
        this.lessonService = lessonService;
    }

    public List<Scenario> getAll() {
        return repository.findAll();
    }

    public Scenario getById(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Scenario not found"));
    }

    @Transactional
    public Scenario create(ScenarioRequest req) {
        validateOptions(req.options());
        Scenario scenario = new Scenario();
        apply(scenario, req);
        Scenario saved = repository.save(scenario);
        if (req.options() != null) {
            saveOptions(saved, req.options());
        }
        return saved;
    }

    @Transactional
    public Scenario update(Long id, ScenarioRequest req) {
        validateOptions(req.options());
        Scenario scenario = getById(id);
        apply(scenario, req);
        Scenario saved = repository.save(scenario);
        if (req.options() != null) {
            responses.deleteByScenarioId(saved.getId());
            options.deleteByScenarioId(saved.getId());
            options.flush();
            saveOptions(saved, req.options());
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Scenario scenario = getById(id);
        responses.deleteByScenarioId(scenario.getId());
        options.deleteByScenarioId(scenario.getId());
        repository.delete(scenario);
    }

    private void apply(Scenario scenario, ScenarioRequest req) {
        scenario.setLesson(lessonService.getById(req.lessonId())); // 404 if lesson doesn't exist
        scenario.setSituation(req.situation().trim());
        if (req.title() != null) {
            scenario.setTitle(req.title().isBlank() ? null : req.title().trim());
        }
        if (req.prompt() != null) {
            scenario.setPrompt(req.prompt().isBlank() ? null : req.prompt().trim());
        }
        if (req.scenarioOrder() != null) {
            scenario.setScenarioOrder(req.scenarioOrder());
        }
    }

    private void validateOptions(List<ScenarioOptionRequest> optionRequests) {
        if (optionRequests == null) return;
        if (optionRequests.size() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Interactive scenarios require at least two options");
        }
        boolean hasRecommended = optionRequests.stream().anyMatch(ScenarioOptionRequest::recommended);
        if (!hasRecommended) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one scenario option must be marked recommended");
        }
    }

    private void saveOptions(Scenario scenario, List<ScenarioOptionRequest> optionRequests) {
        List<ScenarioOption> entities = new ArrayList<>(optionRequests.size());
        for (int i = 0; i < optionRequests.size(); i++) {
            ScenarioOptionRequest item = optionRequests.get(i);
            int order = item.optionOrder() != null ? item.optionOrder() : i + 1;
            entities.add(new ScenarioOption(
                    scenario,
                    item.label().trim(),
                    item.feedback().trim(),
                    item.recommended(),
                    order));
        }
        options.saveAll(entities);
    }
}