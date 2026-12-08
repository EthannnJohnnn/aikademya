package com.csit321g3.tres.dto;

import java.time.Instant;

public record ViewerScenarioAttempt(Long selectedOptionId, boolean recommended, String feedback, Instant respondedAt) {}
