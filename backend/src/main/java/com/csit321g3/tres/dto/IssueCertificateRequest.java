package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IssueCertificateRequest(
    @NotBlank @Size(max = 120) String recipientName
) {}
