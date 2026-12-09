package com.csit321g3.tres.dto;

import java.util.List;

public record SessionResponse(
        Integer userId,
        String email,
        String fullName,
        Integer schoolId,
        String schoolName,
        String divisionName,
        List<String> roles) {}
