package com.csit321g3.tres.dto;

public record CertificateAvailability(Long moduleId, String moduleTitle, boolean eligible,
    String reason, ModuleCertificateResponse certificate) {}
