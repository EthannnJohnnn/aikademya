package com.csit321g3.tres.dto;

public record ViewerLesson(Long id, String title, String contentText, String imageUrl,
                           String imageAlt, Integer lessonOrder, boolean completed) {}
