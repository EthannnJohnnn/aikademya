package com.csit321g3.tres.dto;

public record UploadedImageResponse(
        Long id,
        String url,
        String filename,
        String contentType,
        long sizeBytes) {
}
