package com.csit321g3.tres.dto;

import java.time.Instant;

public record ModuleCertificateResponse(Integer certificateId, Long moduleId,
    String recipientName, String trainingTitle, Instant issuedAt, String verificationCode) {}
