package com.csit321g3.tres.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record ReorderIdsRequest(
        @NotEmpty List<@NotNull @Positive Long> ids) {
}
