package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ViewerScenario;
import com.csit321g3.tres.dto.ViewerScenarioAttempt;
import com.csit321g3.tres.dto.ViewerScenarioOption;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.Scenario;
import com.csit321g3.tres.entity.ScenarioOption;
import com.csit321g3.tres.entity.ScenarioResponse;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.LessonRepository;
import com.csit321g3.tres.repository.ScenarioOptionRepository;
import com.csit321g3.tres.repository.ScenarioRepository;
import com.csit321g3.tres.repository.ScenarioResponseRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScenarioActivityService {
    private final SchoolAccessService access;
    private final LessonRepository lessons;
    private final ScenarioRepository scenarios;
    private final ScenarioOptionRepository options;
    private final ScenarioResponseRepository responses;
    private final LessonProgressService progress;

    public ScenarioActivityService(SchoolAccessService access, LessonRepository lessons,
                                   ScenarioRepository scenarios, ScenarioOptionRepository options,
                                   ScenarioResponseRepository responses, LessonProgressService progress) {
        this.access = access;
        this.lessons = lessons;
        this.scenarios = scenarios;
        this.options = options;
        this.responses = responses;
        this.progress = progress;
    }

    private User teacher(Authentication authentication) {
        var user = access.currentUser(authentication);
        if (!access.hasRole(user, Role.TEACHER)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }

    @Transactional(readOnly = true)
    public List<ViewerScenario> list(Long moduleId, Long lessonId, Authentication authentication) {
        var user = teacher(authentication);
        lessons.findByIdAndModuleId(lessonId, moduleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        List<Scenario> ordered = scenarios.findOrderedByLessonId(lessonId);
        if (ordered.isEmpty()) return List.of();

        List<Long> scenarioIds = ordered.stream().map(Scenario::getId).toList();
        Map<Long, List<ViewerScenarioOption>> optionsByScenario = new HashMap<>();
        for (ScenarioOption option : options.findByScenarioIdInOrderByOptionOrderAscIdAsc(scenarioIds)) {
            optionsByScenario
                    .computeIfAbsent(option.getScenario().getId(), ignored -> new ArrayList<>())
                    .add(new ViewerScenarioOption(option.getId(), option.getLabel(), option.getOptionOrder()));
        }

        Map<Long, ViewerScenarioAttempt> attemptsByScenario = new HashMap<>();
        for (ScenarioResponse response : responses.findByTeacherAndScenarioIds(user.getUserId(), scenarioIds)) {
            attemptsByScenario.put(response.getScenario().getId(), toAttempt(response));
        }

        return ordered.stream()
                .map(scenario -> new ViewerScenario(
                        scenario.getId(),
                        scenario.getTitle(),
                        scenario.getSituation(),
                        scenario.getPrompt(),
                        scenario.getScenarioOrder(),
                        optionsByScenario.getOrDefault(scenario.getId(), List.of()),
                        attemptsByScenario.get(scenario.getId())))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ViewerScenarioAttempt respond(Long moduleId, Long lessonId, Long scenarioId, Long optionId,
                                         Authentication authentication) {
        var user = teacher(authentication);
        progress.lockTeacher(user.getUserId());
        var scenario = scenarios.findLockedByIdAndLessonIdAndLessonModuleId(scenarioId, lessonId, moduleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!options.existsByScenarioId(scenarioId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Scenario has no response options yet");
        }
        var selectedOption = options.findByIdAndScenarioId(optionId, scenarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Instant now = Instant.now();
        ScenarioResponse response = responses.findByTeacherUserIdAndScenarioId(user.getUserId(), scenarioId)
                .map(existing -> {
                    if (!existing.getSelectedOption().getId().equals(optionId)) {
                        existing.setSelectedOption(selectedOption);
                        existing.setRespondedAt(now);
                    }
                    return existing;
                })
                .orElseGet(() -> new ScenarioResponse(user, scenario, selectedOption, now));

        responses.saveAndFlush(response);
        progress.advance(user, scenario.getLesson().getModule());
        return toAttempt(response);
    }

    private ViewerScenarioAttempt toAttempt(ScenarioResponse response) {
        ScenarioOption option = response.getSelectedOption();
        return new ViewerScenarioAttempt(
                option.getId(),
                option.isRecommended(),
                option.getFeedback(),
                response.getRespondedAt());
    }
}
