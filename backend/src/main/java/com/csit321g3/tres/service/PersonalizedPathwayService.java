package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.PersonalizedPathwayModuleResponse;
import com.csit321g3.tres.dto.PersonalizedPathwayResponse;
import com.csit321g3.tres.entity.LearningPathway;
import com.csit321g3.tres.entity.ModuleProgress;
import com.csit321g3.tres.entity.PathwayModule;
import com.csit321g3.tres.entity.ProgressStatus;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.DiagnosticResultRepository;
import com.csit321g3.tres.repository.LearningPathwayRepository;
import com.csit321g3.tres.repository.ModuleProgressRepository;
import com.csit321g3.tres.repository.PathwayModuleRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PersonalizedPathwayService {
    private final SchoolAccessService access;
    private final DiagnosticResultRepository results;
    private final LearningPathwayRepository pathways;
    private final PathwayModuleRepository pathwayModules;
    private final ModuleProgressRepository progress;

    public PersonalizedPathwayService(
            SchoolAccessService access,
            DiagnosticResultRepository results,
            LearningPathwayRepository pathways,
            PathwayModuleRepository pathwayModules,
            ModuleProgressRepository progress) {
        this.access = access;
        this.results = results;
        this.pathways = pathways;
        this.pathwayModules = pathwayModules;
        this.progress = progress;
    }

    @Transactional(readOnly = true)
    public PersonalizedPathwayResponse getLatestForTeacher(Authentication authentication) {
        User teacher = requireTeacher(authentication);
        LearningPathway latest = pathways.findFirstByUser_UserIdOrderByPathwayIdDesc(teacher.getUserId())
                .orElse(null);
        if (latest == null) {
            return new PersonalizedPathwayResponse(null, null, null, List.of());
        }
        var result = latest.getResult();
        Integer resultId = result != null ? result.getResultId() : null;
        String assessmentTitle = result != null
                && result.getAttempt() != null
                && result.getAttempt().getAssessment() != null
                ? result.getAttempt().getAssessment().getTitle()
                : null;
        return buildResponse(teacher, latest, resultId, assessmentTitle);
    }

    @Transactional(readOnly = true)
    public PersonalizedPathwayResponse getForTeacher(Integer resultId, Authentication authentication) {
        User teacher = requireTeacher(authentication);

        var result = results.findById(resultId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!result.getAttempt().getUser().getUserId().equals(teacher.getUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        List<LearningPathway> ownedPathways = pathways
                .findAllByUser_UserIdAndResult_ResultIdOrderByPathwayIdAsc(teacher.getUserId(), resultId);
        if (ownedPathways.size() > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "More than one pathway exists for this result");
        }
        if (ownedPathways.isEmpty()) {
            return new PersonalizedPathwayResponse(
                    resultId, null, result.getAttempt().getAssessment().getTitle(), List.of());
        }

        return buildResponse(
                teacher,
                ownedPathways.getFirst(),
                resultId,
                result.getAttempt().getAssessment().getTitle());
    }

    private User requireTeacher(Authentication authentication) {
        User teacher = access.currentUser(authentication);
        if (!access.hasRole(teacher, Role.TEACHER)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return teacher;
    }

    private PersonalizedPathwayResponse buildResponse(
            User teacher, LearningPathway pathway, Integer resultId, String assessmentTitle) {
        List<PathwayModule> orderedModules = pathwayModules
                .findByPathway_PathwayIdOrderBySequenceNumberAscPathwayModuleIdAsc(pathway.getPathwayId());

        Map<Long, List<ModuleProgress>> progressByModule = progress.findByUserUserId(teacher.getUserId()).stream()
                .collect(Collectors.groupingBy(row -> row.getModule().getId()));
        List<ProgressStatus> statuses = orderedModules.stream()
                .map(row -> latestStatus(progressByModule.get(row.getModule().getId())))
                .toList();
        int nextIndex = -1;
        for (int index = 0; index < statuses.size(); index++) {
            if (statuses.get(index) != ProgressStatus.COMPLETED) {
                nextIndex = index;
                break;
            }
        }

        List<PersonalizedPathwayModuleResponse> modules = new ArrayList<>();
        for (int index = 0; index < orderedModules.size(); index++) {
            PathwayModule row = orderedModules.get(index);
            List<ModuleProgress> moduleProgress = progressByModule.get(row.getModule().getId());
            modules.add(new PersonalizedPathwayModuleResponse(
                    row.getModule().getId(),
                    row.getModule().getTitle(),
                    row.getModule().getDescription(),
                    row.getSequenceNumber(),
                    statuses.get(index),
                    latestUpdatedAt(moduleProgress),
                    index == nextIndex));
        }

        return new PersonalizedPathwayResponse(
                resultId,
                pathway.getPathwayId(),
                assessmentTitle,
                modules);
    }

    private ProgressStatus latestStatus(List<ModuleProgress> rows) {
        if (rows == null || rows.isEmpty()) return ProgressStatus.NOT_STARTED;
        // Match LessonProgressService: a historical COMPLETED state is never downgraded.
        return rows.stream().map(ModuleProgress::getStatus).max(Comparator.naturalOrder())
                .orElse(ProgressStatus.NOT_STARTED);
    }

    private Instant latestUpdatedAt(List<ModuleProgress> rows) {
        if (rows == null) return null;
        return rows.stream().map(ModuleProgress::getUpdatedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
    }
}
