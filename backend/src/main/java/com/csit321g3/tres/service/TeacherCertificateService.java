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
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TeacherCertificateService {
    private final CertificateRepository certificates;
    private final ModuleProgressRepository progress;
    private final LearningModuleRepository modules;
    private final UserRepository users;
    private final SchoolAccessService access;
    private final CertificatePdfService pdf;

    public TeacherCertificateService(CertificateRepository certificates, ModuleProgressRepository progress,
            LearningModuleRepository modules, UserRepository users, SchoolAccessService access, CertificatePdfService pdf) {
        this.certificates = certificates; this.progress = progress; this.modules = modules;
        this.users = users; this.access = access; this.pdf = pdf;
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

    public List<CertificateAvailability> availability(Authentication authentication) {
        User user = teacher(authentication);
        Map<Long, CertificateAvailability> result = new TreeMap<>();
        for (ModuleProgress p : progress.findByUserUserId(user.getUserId())) {
            Long id = p.getModule().getId();
            boolean completed = p.getStatus() == ProgressStatus.COMPLETED;
            if (!result.containsKey(id) || completed) {
                result.put(id, new CertificateAvailability(id, p.getModule().getTitle(), completed,
                    completed ? "Recorded module status is Completed." : "Record this module as Completed before requesting a certificate.", null));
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
        boolean completed = progress.findByUserUserId(user.getUserId()).stream().anyMatch(p ->
            moduleId.equals(p.getModule().getId()) && p.getStatus() == ProgressStatus.COMPLETED);
        if (!completed) throw new ResponseStatusException(HttpStatus.CONFLICT, "Module is not recorded as Completed");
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
