package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.*;
import com.csit321g3.tres.service.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/my-certificates")
public class TeacherCertificateController {
    private final TeacherCertificateService service;
    private final CertificatePdfService pdf;
    public TeacherCertificateController(TeacherCertificateService service, CertificatePdfService pdf) {
        this.service = service; this.pdf = pdf;
    }
    private void noSelectors(Map<String, String> parameters) {
        if (!parameters.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
    @GetMapping
    public ResponseEntity<List<CertificateAvailability>> list(Authentication auth, @RequestParam Map<String, String> parameters) {
        noSelectors(parameters);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.availability(auth));
    }
    @PostMapping("/modules/{moduleId}")
    public ResponseEntity<ModuleCertificateResponse> issue(Authentication auth, @PathVariable Long moduleId,
            @Valid @RequestBody IssueCertificateRequest request, @RequestParam Map<String, String> parameters) {
        noSelectors(parameters);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.issue(auth, moduleId, request));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ModuleCertificateResponse> find(Authentication auth, @PathVariable Integer id,
            @RequestParam Map<String, String> parameters) {
        noSelectors(parameters);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.find(auth, id));
    }
    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> download(Authentication auth, @PathVariable Integer id,
            @RequestParam Map<String, String> parameters) {
        noSelectors(parameters);
        ModuleCertificateResponse certificate = service.find(auth, id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename("certificate-" + certificate.verificationCode() + ".pdf").build().toString())
            .body(pdf.generate(certificate));
    }
}
