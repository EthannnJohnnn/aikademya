package com.csit321g3.tres.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record AccountUpdateRequest(
    @NotBlank @Email @Size(max = 254)
    @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") String email
) {
    public AccountUpdateRequest {
        if (email != null) email = email.trim().toLowerCase(Locale.ROOT);
    }
}
