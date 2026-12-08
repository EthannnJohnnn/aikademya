package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.CompetencyModuleResponse;
import com.csit321g3.tres.entity.Competency;
import com.csit321g3.tres.entity.CompetencyModule;
import com.csit321g3.tres.entity.LearningModule;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.CompetencyModuleRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CompetencyModuleService {
    private static final String ADMINISTRATOR = "Administrator";

    private final SchoolAccessService access;
    private final CompetencyService competencies;
    private final LearningModuleService modules;
    private final CompetencyModuleRepository mappings;

    public CompetencyModuleService(SchoolAccessService access, CompetencyService competencies,
                                   LearningModuleService modules, CompetencyModuleRepository mappings) {
        this.access = access;
        this.competencies = competencies;
        this.modules = modules;
        this.mappings = mappings;
    }

    private User requireTeacherOrAdmin(Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, Role.TEACHER) && !access.hasRole(user, ADMINISTRATOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private User requireAdministrator(Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, ADMINISTRATOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    @Transactional(readOnly = true)
    public List<CompetencyModuleResponse> listForAuthenticatedUser(Integer competencyId, Authentication authentication) {
        requireTeacherOrAdmin(authentication);
        competencies.findById(competencyId);
        return mappings.findMappedModules(competencyId);
    }

    @Transactional(readOnly = true)
    public List<CompetencyModuleResponse> listForAdmin(Integer competencyId, Authentication authentication) {
        requireAdministrator(authentication);
        competencies.findById(competencyId);
        return mappings.findMappedModules(competencyId);
    }

    @Transactional
    public CompetencyModuleResponse upsert(Integer competencyId, Long moduleId, Integer displayOrder,
                                           Authentication authentication) {
        requireAdministrator(authentication);
        Competency competency = competencies.findById(competencyId);
        LearningModule module = modules.getById(moduleId);
        CompetencyModule mapping = mappings.findByCompetencyCompetencyIdAndModuleId(competencyId, moduleId)
                .map(existing -> {
                    existing.setDisplayOrder(displayOrder);
                    return existing;
                })
                .orElseGet(() -> new CompetencyModule(competency, module, displayOrder));
        CompetencyModule saved = mappings.save(mapping);
        return new CompetencyModuleResponse(module.getId(), module.getTitle(), module.getDescription(), saved.getDisplayOrder());
    }

    @Transactional
    public void remove(Integer competencyId, Long moduleId, Authentication authentication) {
        requireAdministrator(authentication);
        CompetencyModule mapping = mappings.findByCompetencyCompetencyIdAndModuleId(competencyId, moduleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Competency module mapping not found"));
        mappings.delete(mapping);
    }
}
