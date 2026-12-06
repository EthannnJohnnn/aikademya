package com.csit321g3.tres.controller;

import com.csit321g3.tres.dto.SchoolDashboardResponse;
import com.csit321g3.tres.service.SchoolDashboardService;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/school-dashboard")
public class SchoolDashboardController {
    private final SchoolDashboardService service;

    public SchoolDashboardController(SchoolDashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<SchoolDashboardResponse> get(Authentication authentication,
            @RequestParam Map<String, String> parameters) {
        // This endpoint never accepts a client-selected school or user.
        if (!parameters.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dashboard query parameters are not supported");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.get(authentication));
    }
}
