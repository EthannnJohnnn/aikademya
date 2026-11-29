package com.csit321g3.tres.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record RegistrationRequest(
    @NotBlank @Email @Size(max = 254) @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") String email,
    @NotBlank @Size(min = 8, max = 72) String password
) {
    public RegistrationRequest {
        if (email != null) email = email.trim().toLowerCase(Locale.ROOT);
    }
}
