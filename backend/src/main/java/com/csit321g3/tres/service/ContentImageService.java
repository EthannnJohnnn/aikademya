package com.csit321g3.tres.service;

import com.csit321g3.tres.dto.UploadedImageResponse;
import com.csit321g3.tres.entity.Role;
import com.csit321g3.tres.entity.UploadedImage;
import com.csit321g3.tres.entity.User;
import com.csit321g3.tres.repository.UploadedImageRepository;
import java.io.IOException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ContentImageService {
    public static final long MAX_SIZE_BYTES = 2L * 1024 * 1024;
    private static final String ADMINISTRATOR = "Administrator";

    private final SchoolAccessService access;
    private final UploadedImageRepository repository;

    public ContentImageService(SchoolAccessService access, UploadedImageRepository repository) {
        this.access = access;
        this.repository = repository;
    }

    @Transactional
    public UploadedImageResponse upload(MultipartFile file, Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, ADMINISTRATOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator role is required");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file must be 2 MB or smaller");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded image");
        }
        if (bytes.length == 0 || bytes.length > MAX_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file must be between 1 byte and 2 MB");
        }

        String detectedType = detectImageMime(bytes);
        if (detectedType == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unsupported image format. Upload a PNG, JPEG, WebP, or GIF image.");
        }

        String safeName = sanitizeFilename(file.getOriginalFilename(), detectedType);
        UploadedImage saved = repository.save(new UploadedImage(safeName, detectedType, bytes, Instant.now()));
        return new UploadedImageResponse(
                saved.getId(),
                "/api/images/" + saved.getId(),
                saved.getFilename(),
                saved.getContentType(),
                saved.getSizeBytes());
    }

    @Transactional(readOnly = true)
    public UploadedImage load(Long imageId, Authentication authentication) {
        User user = access.currentUser(authentication);
        if (!access.hasRole(user, Role.TEACHER) && !access.hasRole(user, ADMINISTRATOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return repository.findById(imageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));
    }

    private static String detectImageMime(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return "image/png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (bytes.length >= 6
                && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8'
                && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a') {
            return "image/gif";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private static String sanitizeFilename(String original, String mime) {
        String ext = switch (mime) {
            case "image/png" -> "png";
            case "image/jpeg" -> "jpg";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            default -> "img";
        };
        if (original == null || original.isBlank()) return "lesson-image." + ext;
        String base = original.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        base = base.replaceAll("[^A-Za-z0-9._-]", "_").trim();
        if (base.isBlank() || base.equals(".") || base.equals("..")) return "lesson-image." + ext;
        return base.length() > 255 ? base.substring(0, 255) : base;
    }
}
