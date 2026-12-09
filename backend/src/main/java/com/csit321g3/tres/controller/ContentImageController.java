package com.csit321g3.tres.controller;

import com.csit321g3.tres.entity.UploadedImage;
import com.csit321g3.tres.service.ContentImageService;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/images")
public class ContentImageController {
    private final ContentImageService imageService;

    public ContentImageController(ContentImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping("/{imageId}")
    public ResponseEntity<byte[]> getImage(
            @PathVariable @Positive Long imageId,
            Authentication authentication) {
        UploadedImage image = imageService.load(imageId, authentication);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(image.getData());
    }
}
