package com.csit321g3.tres.dto;

import java.net.URI;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record LessonRequest(
        @NotNull @Positive Long moduleId,
        @NotBlank @Size(max = 255) String title,
        @Size(max = 16000) String contentText,
        @Size(max = 2048) String imageUrl,
        @Size(max = 255) String imageAlt,
        @Positive Integer lessonOrder) {

    @AssertTrue(message = "Use an absolute HTTPS image URL or uploaded /api/images/{id} path")
    public boolean isImageUrlValid() {
        if (imageUrl == null || imageUrl.isEmpty()) return true;
        if (imageUrl.matches("^/api/images/[1-9]\\d*$")) return true;
        try {
            URI uri = URI.create(imageUrl);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                && uri.getRawUserInfo() == null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
