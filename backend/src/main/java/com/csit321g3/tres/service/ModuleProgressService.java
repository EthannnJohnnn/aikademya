package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.ModuleProgressRequest;
import com.csit321g3.tres.dto.ModuleProgressResponse;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ModuleProgressService {
    private final ModuleProgressRepository repository;
    private final UserRepository users;
    private final LearningModuleRepository modules;
    private final SchoolAccessService access;

    public ModuleProgressService(ModuleProgressRepository repository, UserRepository users,
            LearningModuleRepository modules, SchoolAccessService access) {
        this.repository = repository; this.users = users; this.modules = modules; this.access = access;
    }

    private ModuleProgressResponse toResponse(ModuleProgress row) {
        return new ModuleProgressResponse(row.getProgressId(), row.getUser().getUserId(),
            row.getModule().getId(), row.getStatus(), row.getUpdatedAt());
    }

    private ModuleProgress findEntity(Integer id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ModuleProgress not found"));
    }

    private User requireSchoolAdminForTeacher(Integer userId, Authentication authentication) {
        User admin = access.administrator(authentication);
        User target = users.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        boolean sameSchoolTeacher = target.getSchool() != null
            && admin.getSchool().getSchoolId().equals(target.getSchool().getSchoolId())
            && access.hasRole(target, "Teacher");
        if (!sameSchoolTeacher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return target;
    }

    private void apply(ModuleProgress row, ModuleProgressRequest request, User user) {
        LearningModule module = modules.findById(request.moduleId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Learning module not found"));
        boolean differentModule = row.getModule() == null || !row.getModule().getId().equals(module.getId());
        ProgressStatus next = request.status() != null ? request.status()
            : differentModule ? ProgressStatus.NOT_STARTED : row.getStatus();
        if (differentModule || next != row.getStatus()) row.setUpdatedAt(Instant.now());
        row.setStatus(next); row.setUser(user); row.setModule(module);
    }

    @Transactional(readOnly = true)
    public List<ModuleProgressResponse> findAll(Authentication authentication) {
        User current = access.currentUser(authentication);
        List<ModuleProgress> visible;
        if (access.hasRole(current, "Administrator")) {
            visible = repository.findSchoolTeacherProgress(access.administrator(authentication).getSchool().getSchoolId());
        } else if (access.hasRole(current, "Teacher")) {
            visible = repository.findByUserUserId(current.getUserId());
        } else throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return visible.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ModuleProgressResponse findById(Integer id, Authentication authentication) {
        ModuleProgress row = findEntity(id);
        User current = access.currentUser(authentication);
        boolean own = current.getUserId().equals(row.getUser().getUserId()) && access.hasRole(current, "Teacher");
        boolean schoolTeacher = access.hasRole(current, "Administrator") && current.getSchool() != null
            && row.getUser().getSchool() != null
            && current.getSchool().getSchoolId().equals(row.getUser().getSchool().getSchoolId())
            && access.hasRole(row.getUser(), "Teacher");
        if (!own && !schoolTeacher) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return toResponse(row);
    }

    public ModuleProgressResponse create(ModuleProgressRequest request, Authentication authentication) {
        User target = requireSchoolAdminForTeacher(request.userId(), authentication);
        ModuleProgress row = new ModuleProgress(); apply(row, request, target);
        return toResponse(repository.save(row));
    }

    public ModuleProgressResponse update(Integer id, ModuleProgressRequest request, Authentication authentication) {
        User target = requireSchoolAdminForTeacher(request.userId(), authentication);
        ModuleProgress row = findEntity(id);
        if (!row.getUser().getUserId().equals(target.getUserId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        apply(row, request, target);
        return toResponse(repository.save(row));
    }

    public void delete(Integer id, Authentication authentication) {
        ModuleProgress row = findEntity(id);
        requireSchoolAdminForTeacher(row.getUser().getUserId(), authentication);
        repository.delete(row);
    }
}
