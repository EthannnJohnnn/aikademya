package com.csit321g3.tres.dto;

import java.util.List;

public record SessionResponse(Integer userId, String email, Integer schoolId, List<String> roles) {}
