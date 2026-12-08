package com.csit321g3.tres.dto;

public record AdminLessonResponse(
        Long id,
        Long moduleId,
        String title,
        String contentText,
        String imageUrl,
        String imageAlt,
        Integer lessonOrder,
        long scenarioCount) {}
