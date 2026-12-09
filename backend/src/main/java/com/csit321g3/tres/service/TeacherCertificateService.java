package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.*;
import com.csit321g3.tres.entity.*;
import com.csit321g3.tres.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TeacherCertificateService {
    private final CertificateRepository certificates;
    private final ModuleProgressRepository progress;
    private final LearningModuleRepository modules;
    private final LessonRepository lessons;
    private final ScenarioRepository scenarios;
    private final DiagnosticResultRepository diagnosticResults;
    private final UserRepository users;
    private final SchoolAccessService access;
    private final CertificatePdfService pdf;

    private record Eligibility(boolean eligible, String reason) {}

    public TeacherCertificateService(
            CertificateRepository certificates,
            ModuleProgressRepository progress,
            LearningModuleRepository modules,
            LessonRepository lessons,
            ScenarioRepository scenarios,
            DiagnosticResultRepository diagnosticResults,
            UserRepository users,
            SchoolAccessService access,
            CertificatePdfService pdf) {
        this.certificates = certificates;
        this.progress = progress;
        this.modules = modules;
        this.lessons = lessons;
        this.scenarios = scenarios;
        this.diagnosticResults = diagnosticResults;
        this.users = users;
        this.access = access;
        this.pdf = pdf;
    }

    private User teacher(Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, "Teacher")) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return user;
    }

    private boolean isAward(Certificate certificate) {
        return certificate.getAwardModuleId() != null && certificate.getRecipientName() != null
            && certificate.getTrainingTitle() != null && certificate.getIssuedAt() != null;
    }

    private ModuleCertificateResponse response(Certificate c) {
        return new ModuleCertificateResponse(c.getCertificateId(), c.getAwardModuleId(), c.getRecipientName(),
            c.getTrainingTitle(), c.getIssuedAt(), c.getVerificationCode());
    }

    private Eligibility evaluateEligibility(User user, LearningModule module, boolean hasDiagnostic) {
        List<String> missing = new ArrayList<>();
        if (!hasDiagnostic) {
            missing.add("complete the AI Literacy Diagnostic");
        }

        List<ViewerLesson> moduleLessons = lessons.findForViewer(module.getId(), user.getUserId());
        if (moduleLessons.isEmpty()) {
            missing.add("wait for published lessons in this module");
        } else {
            long incompleteLessons = moduleLessons.stream()
                .filter(lesson -> !lesson.completed()
                    || (!StringUtils.hasText(lesson.contentText()) && !StringUtils.hasText(lesson.imageUrl())))
                .count();
            if (incompleteLessons > 0) {
                missing.add("finish " + incompleteLessons + (incompleteLessons == 1 ? " remaining lesson" : " remaining lessons"));
            }
        }

        long unpassedScenarios = scenarios.countUnpassedInteractiveByModule(module.getId(), user.getUserId());
        if (unpassedScenarios > 0) {
            missing.add("pass " + unpassedScenarios
                + (unpassedScenarios == 1 ? " practice scenario with the recommended choice"
                    : " practice scenarios with the recommended choice"));
        }

        if (missing.isEmpty()) {
            return new Eligibility(true, "All diagnostic, lesson, and practice scenario requirements are complete.");
        }
        String joined = missing.size() == 1
            ? missing.getFirst()
            : String.join(", ", missing.subList(0, missing.size() - 1)) + " and " + missing.getLast();
        String sentence = Character.toUpperCase(joined.charAt(0)) + joined.substring(1) + " to unlock this certificate.";
        return new Eligibility(false, sentence);
    }

    public List<CertificateAvailability> availability(Authentication authentication) {
        User user = teacher(authentication);
        boolean hasDiagnostic = diagnosticResults.existsByAttempt_User_UserId(user.getUserId());
        Map<Long, CertificateAvailability> result = new TreeMap<>();
        for (ModuleProgress p : progress.findByUserUserId(user.getUserId())) {
            LearningModule module = p.getModule();
            Long id = module.getId();
            if (!result.containsKey(id)) {
                Eligibility check = evaluateEligibility(user, module, hasDiagnostic);
                result.put(id, new CertificateAvailability(id, module.getTitle(), check.eligible(), check.reason(), null));
            }
        }
        for (Certificate c : certificates.findByUserUserIdAndAwardModuleIdIsNotNullOrderByCertificateIdDesc(user.getUserId())) {
            if (isAward(c)) result.put(c.getAwardModuleId(), new CertificateAvailability(c.getAwardModuleId(),
                c.getTrainingTitle(), false, "Certificate already issued.", response(c)));
        }
        return List.copyOf(result.values());
    }

    @Transactional
    public ModuleCertificateResponse issue(Authentication authentication, Long moduleId, IssueCertificateRequest request) {
        User current = teacher(authentication);
        // Serialize issuance for this teacher, including concurrent first requests.
        User user = users.lockForCertificateIssuance(current.getUserId()).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Optional<Certificate> existing = certificates.findByUserUserIdAndAwardModuleId(user.getUserId(), moduleId);
        if (existing.isPresent()) {
            if (!isAward(existing.get())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Incomplete award record");
            return response(existing.get());
        }
        LearningModule module = modules.findById(moduleId).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Module not found"));
        boolean hasDiagnostic = diagnosticResults.existsByAttempt_User_UserId(user.getUserId());
        Eligibility check = evaluateEligibility(user, module, hasDiagnostic);
        if (!check.eligible()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, check.reason());
        }
        String name = request.recipientName().strip().replaceAll("\\s+", " ");
        pdf.validateText(name);
        pdf.validateText(module.getTitle());
        Certificate c = new Certificate();
        c.setUser(user); c.setAwardModuleId(moduleId); c.setRecipientName(name);
        c.setTrainingTitle(module.getTitle()); c.setIssuedAt(Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        c.setVerificationCode(UUID.randomUUID().toString());
        return response(certificates.saveAndFlush(c));
    }

    public ModuleCertificateResponse find(Authentication authentication, Integer id) {
        User user = teacher(authentication);
        return certificates.findByCertificateIdAndUserUserId(id, user.getUserId()).filter(this::isAward)
            .map(this::response).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
