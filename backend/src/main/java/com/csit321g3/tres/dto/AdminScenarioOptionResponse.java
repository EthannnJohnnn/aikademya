package com.csit321g3.tres.dto;

public record AdminScenarioOptionResponse(
        Long id,
        String label,
        String feedback,
        boolean recommended,
        Integer optionOrder) {}
